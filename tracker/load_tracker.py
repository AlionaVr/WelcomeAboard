"""Load docs/tasks.csv into the ERPNext tracker: project "Welcome Aboard" with its phases and tasks.

Run by tracker/load.sh inside the backend container, from the sites directory, with the bench's Python:
    ../env/bin/python load_tracker.py <site> <tasks.csv> <owner>
`bench execute` would do the same init/connect/commit, but it only imports installed apps.

Idempotent: it creates what is missing and finds tasks by the plan ID at the start of their subject.
The plan owns a task's subject, its Result and Done when paragraphs, its expected time, its parent and its
Depends On rows (added, never removed), and a rerun brings them in line with the CSV. People own the rest:
status, the Notes paragraph, comments and dates are never touched, and nothing is deleted.
Tasks are written as the owner's user, so their history shows the owner (PLAN section 8); setup stays Administrator.
All changes commit together at the end, or none on an error.
"""

import csv
import html
import re
import sys

import frappe
from erpnext import get_default_company
from frappe.custom.doctype.property_setter.property_setter import make_property_setter
from frappe.permissions import add_permission, update_permission_property

PROJECT = "Welcome Aboard"
PLAN_URL = "https://github.com/AlionaVr/WelcomeAboard/blob/main/docs/PLAN.md"
# First commit of the plan repository and the submission deadline (PLAN Decision log Q3).
START_DATE, END_DATE = "2026-12-03", "2026-12-08"
READER_ROLE = "Tracker Reader"
# Reviewer account that reads the tracker; the owner sets its password by hand. .example never receives mail.
REVIEWER = "tracker-reviewer@welcome-aboard.example"
# PLAN section 8 estimate: S = 2 h, M = 4 h, L = 8 h.
HOURS = {"S": 2, "M": 4, "L": 8}
PLAN_ID = re.compile(r"[PT]\d+")

PROJECT_NOTES = f"""\
<p>Tracker for Welcome Aboard: an access request filed in ERPNext is approved with one button in Telegram.</p>
<p>The plan is <a href="{PLAN_URL}">docs/PLAN.md</a>; codes such as (2.4), E5 or Q7 point to its sections, edge
cases and decisions. Phases P0 to P8 group the tasks in the order of work, and Depends On lists what comes first.
Each task says what it delivers (Result), how it is checked (Done when) and what we learned (Notes).</p>
<p>Statuses: Open, Working, Pending Review (works, not re-checked yet), Completed. Dropped work is Cancelled with
a reason. Plan changes are comments that start with "Plan change:".</p>
"""


def main(site, csv_path, owner):
    frappe.init(site=site, sites_path=".")
    frappe.connect()
    try:
        rows = read_rows(csv_path)
        changes, warnings = [], []
        enable_task_history(changes)
        setup_reader(changes)
        project = ensure_project(changes)
        if owner == "Administrator" or not frappe.db.exists("User", {"name": owner, "enabled": 1}):
            frappe.throw(f"TRACKER_OWNER must be an enabled user other than Administrator, not {owner!r}")
        frappe.set_user(owner)
        load_tasks(project, rows, changes, warnings)
        frappe.db.commit()
    finally:
        frappe.destroy()

    for line in changes + [f"WARNING: {warning}" for warning in warnings]:
        print(line)
    print(f"{len(rows)} plan rows, {len(changes)} changes, {len(warnings)} warnings")


def read_rows(csv_path):
    with open(csv_path, encoding="utf-8", newline="") as file:
        rows = list(csv.DictReader(file))
    ids = [row["id"] for row in rows]
    links = {row["phase"] for row in rows} | {d.strip() for row in rows for d in row["depends_on"].split(",")}
    unknown = sorted(links - set(ids) - {""})
    if not rows or len(set(ids)) != len(ids) or unknown:
        frappe.throw(
            f"{csv_path}: no rows, duplicate IDs or unknown IDs {unknown}; regenerate it with tracker/PlanToCsv.java"
        )
    return rows


def enable_task_history(changes):
    """Task does not track changes by default, so status moves would be missing from its timeline."""
    if frappe.get_meta("Task").track_changes:
        return
    make_property_setter("Task", None, "track_changes", 1, "Check", for_doctype=True, is_system_generated=False)
    frappe.clear_cache(doctype="Task")
    changes.append("Task: track changes on")


def setup_reader(changes):
    """A role that reads the tracker and a reviewer account that holds only this role.

    No write rights; like any reader in Frappe it can still comment, like and assign, and the timeline shows it."""
    if not frappe.db.exists("Role", READER_ROLE):
        frappe.get_doc({"doctype": "Role", "role_name": READER_ROLE, "desk_access": 1}).insert()
        changes.append(f"role {READER_ROLE} created")

    for doctype in ("Project", "Task"):
        if not frappe.db.exists("Custom DocPerm", {"parent": doctype, "role": READER_ROLE, "permlevel": 0}):
            # Same as Role Permissions Manager: the standard rules are copied, then this one is added.
            add_permission(doctype, READER_ROLE, 0)
            update_permission_property(doctype, READER_ROLE, 0, "report", 1)
            changes.append(f"{doctype}: read and report for {READER_ROLE}")

    if not frappe.db.exists("User", REVIEWER):
        # Frappe lists a module's workspace when any report in it is readable; block all but Projects.
        blocked = frappe.get_all("Module Def", filters={"name": ["!=", "Projects"]}, pluck="name")
        frappe.get_doc(
            {
                "doctype": "User",
                "email": REVIEWER,
                "first_name": "Tracker",
                "last_name": "Reviewer",
                "send_welcome_email": 0,
                "roles": [{"role": READER_ROLE}],
                "default_workspace": "Projects",
                "block_modules": [{"module": module} for module in blocked],
            }
        ).insert()
        changes.append(f"user {REVIEWER} created without a password")
    elif READER_ROLE not in frappe.get_roles(REVIEWER):
        frappe.get_doc("User", REVIEWER).add_roles(READER_ROLE)
        changes.append(f"user {REVIEWER}: role {READER_ROLE} added")


def ensure_project(changes):
    names = frappe.get_all("Project", filters={"project_name": PROJECT}, pluck="name")
    if len(names) > 1:
        frappe.throw(f"{len(names)} projects named {PROJECT}: {names}")
    if names:
        return names[0]

    project = frappe.get_doc(
        {
            "doctype": "Project",
            "project_name": PROJECT,
            "company": get_default_company() or frappe.throw("no default company: finish the setup wizard"),
            "expected_start_date": START_DATE,
            "expected_end_date": END_DATE,
            "percent_complete_method": "Task Completion",
            "notes": PROJECT_NOTES,
        }
    ).insert()
    changes.append(f"project {PROJECT} created as {project.name}")
    return project.name


def load_tasks(project, rows, changes, warnings):
    tasks = existing_tasks(project)

    # Pass 1: create the missing tasks in plan order, unlinked: a task may depend on one created later.
    for row in rows:
        if row["id"] in tasks:
            continue
        task = frappe.get_doc(
            {
                "doctype": "Task",
                "project": project,
                "subject": f"{row['id']} {row['subject']}",
                "is_group": 0 if row["phase"] else 1,
                "expected_time": HOURS.get(row["size"], 0),
                "description": describe(row),
            }
        ).insert()
        tasks[row["id"]] = task.name
        changes.append(f"{row['id']}: created as {task.name}")

    # Pass 2: bring the plan's part of every task in line with its row, now that every ID has a task.
    for row in rows:
        task = frappe.get_doc("Task", tasks[row["id"]])
        done = sync_task(task, row, tasks, warnings)
        if done:
            task.save()
            changes.append(f"{row['id']}: " + ", ".join(done))


def sync_task(task, row, tasks, warnings):
    """Set the fields the plan owns from the row; return what changed. Status and Notes stay as people left them."""
    done = []
    subject = f"{row['id']} {row['subject']}"
    if task.subject != subject:
        task.subject = subject
        done.append("subject")
    if task.expected_time != HOURS.get(row["size"], 0):
        task.expected_time = HOURS.get(row["size"], 0)
        done.append("expected time")
    description = plan_description(task.description or "", row)
    if description is None:
        warnings.append(f"{row['id']}: no Result or Done when paragraph in the description; update it by hand")
    elif description != (task.description or ""):
        task.description = description
        done.append("description")
    parent = tasks[row["phase"]] if row["phase"] else None
    if (task.parent_task or None) != parent:
        task.parent_task = parent
        done.append(f"parent {row['phase'] or 'none'}")
    linked = {link.task for link in task.depends_on}
    for dependency in filter(None, (item.strip() for item in row["depends_on"].split(","))):
        if tasks[dependency] not in linked:
            task.append("depends_on", {"task": tasks[dependency]})
            done.append(f"depends on {dependency}")
    return done


def existing_tasks(project):
    """Plan ID -> Task name, from the first word of each subject in the project."""
    tasks = {}
    for task in frappe.get_all("Task", filters={"project": project}, fields=["name", "subject"], order_by="name"):
        plan_id = task.subject.split(" ", 1)[0]
        if not PLAN_ID.fullmatch(plan_id):
            continue
        if plan_id in tasks:
            frappe.throw(f"two tasks with ID {plan_id}: {tasks[plan_id]} and {task.name}")
        tasks[plan_id] = task.name
    return tasks


def describe(row):
    """Task description in the section 8 template: Result, Done when, Notes. A phase has one plan paragraph."""
    if not row["phase"]:
        notes = f" {inline(row['notes'])}" if row["notes"] else ""
        return f"<p>Phase of the plan: its work items are the child tasks of this group.{notes}</p>"
    return (
        paragraph("Result", row["result"])
        + paragraph("Done when", row["done_when"])
        + paragraph("Notes", row["notes"] or "—")
    )


def plan_description(current, row):
    """The current description with the plan's paragraphs taken from the row, or None if one is missing.

    A phase description belongs to the plan. In a work item only Result and Done when do; Notes and anything
    else people wrote stay. Paragraphs are compared as text, because the desk editor rewrites the HTML."""
    if not current:
        return describe(row)
    if not row["phase"]:
        return current if text_of(current) == text_of(describe(row)) else describe(row)
    for label, field in (("Result", "result"), ("Done when", "done_when")):
        wanted = paragraph(label, row[field])
        found = re.search(rf"<p[^>]*>\s*<strong>{label}:</strong>.*?</p>", current, re.S)
        if not found:
            return None
        if text_of(found.group()) != text_of(wanted):
            current = current[: found.start()] + wanted + current[found.end() :]
    return current


def paragraph(label, text):
    return f"<p><strong>{label}:</strong> {inline(text)}</p>"


def inline(text):
    """Plan text as HTML; inline `code` stays code."""
    return re.sub(r"`([^`]+)`", r"<code>\1</code>", html.escape(text, quote=False))


def text_of(fragment):
    """Visible text of an HTML fragment, whitespace collapsed (the editor adds &nbsp; and wrappers)."""
    return " ".join(html.unescape(re.sub(r"<[^>]+>", "", fragment)).split())


if __name__ == "__main__":
    if len(sys.argv) != 4:
        sys.exit("usage: load_tracker.py <site> <tasks.csv> <owner>")
    main(*sys.argv[1:4])
