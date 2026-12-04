"""Load docs/tasks.csv into the ERPNext tracker: project "Welcome Aboard" with its phases and tasks.

Run by tracker/load.sh inside the backend container, from the sites directory, with the bench's Python:
    ../env/bin/python load_tracker.py <site> <tasks.csv>
`bench execute` would do the same init/connect/commit, but it only imports installed apps.

Idempotent: it creates what is missing and links tasks by the plan ID at the start of their subject.
It never deletes anything and never rewrites a task's text or status: those belong to the people
working in the tracker. All changes commit together at the end, or none on an error.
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
# Read-only reviewer account; the owner sets its password by hand. .example never receives mail.
REVIEWER = "tracker-reviewer@welcome-aboard.example"
# PLAN section 8 estimate: S = 2 h, M = 4 h, L = 8 h.
HOURS = {"S": 2, "M": 4, "L": 8}
PLAN_ID = re.compile(r"[PT]\d+")

PROJECT_NOTES = f"""\
<p>Tracker of the Welcome Aboard test assignment: an access request filed in ERPNext is approved with one
button in Telegram, and Activepieces carries the messages both ways.</p>
<p>Plan and decisions: <a href="{PLAN_URL}">docs/PLAN.md</a>. Numbers in parentheses such as (2.4) are its
sections, E-numbers are edge cases from its section 4, F and Q numbers are decisions in its Decision log.</p>
<p>How to read: the phases P0 to P8 are group tasks, and their child tasks are the work items in execution
order (Tree view, or the list sorted by ID). Every subject starts with the plan ID, and Depends On lists the
tasks that must come first. Each description has Result (what exists after), Done when (the checkable
criterion) and Notes (decisions and surprises).</p>
<p>Statuses: Open, Working, Pending Review (works on the live system, not yet re-checked), Completed. Dropped
work is Cancelled with a reason, never deleted. A plan change is a comment "Plan change: ... because ..." on the
affected task, and new work gets a task titled "Plan change: ...".</p>
"""


def main(site, csv_path):
    frappe.init(site=site, sites_path=".")
    frappe.connect()
    try:
        rows = read_rows(csv_path)
        changes = []
        enable_task_history(changes)
        setup_reader(changes)
        project = ensure_project(changes)
        load_tasks(project, rows, changes)
        frappe.db.commit()
    finally:
        frappe.destroy()

    for change in changes:
        print(change)
    print(f"{len(rows)} plan rows, {len(changes)} changes")


def read_rows(csv_path):
    with open(csv_path, encoding="utf-8", newline="") as file:
        rows = list(csv.DictReader(file))
    ids = [row["id"] for row in rows]
    if not rows or len(set(ids)) != len(ids):
        frappe.throw(f"{csv_path}: no rows or duplicate IDs; regenerate it with tracker/PlanToCsv.java")
    return rows


def enable_task_history(changes):
    """Task does not track changes by default, so status moves would be missing from its timeline."""
    if frappe.get_meta("Task").track_changes:
        return
    make_property_setter("Task", None, "track_changes", 1, "Check", for_doctype=True, is_system_generated=False)
    frappe.clear_cache(doctype="Task")
    changes.append("Task: track changes on")


def setup_reader(changes):
    """Read-only role for the tracker and a reviewer account that holds only this role."""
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


def load_tasks(project, rows, changes):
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

    # Pass 2: parent task (the plan decides the phase) and missing Depends On rows (never removed).
    for row in rows:
        task = frappe.get_doc("Task", tasks[row["id"]])
        done = []
        parent = tasks[row["phase"]] if row["phase"] else None
        if (task.parent_task or None) != parent:
            task.parent_task = parent
            done.append(f"parent {row['phase'] or 'none'}")
        linked = {link.task for link in task.depends_on}
        for dependency in filter(None, (item.strip() for item in row["depends_on"].split(","))):
            if tasks[dependency] not in linked:
                task.append("depends_on", {"task": tasks[dependency]})
                done.append(f"depends on {dependency}")
        if done:
            task.save()
            changes.append(f"{row['id']}: " + ", ".join(done))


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
    """Task description in the section 8 template; inline `code` from the plan is kept as code."""

    def inline(text):
        return re.sub(r"`([^`]+)`", r"<code>\1</code>", html.escape(text, quote=False))

    if not row["phase"]:
        notes = f" {inline(row['notes'])}" if row["notes"] else ""
        return f"<p>Phase of the plan: its work items are the child tasks of this group.{notes}</p>"
    return (
        f"<p><strong>Result:</strong> {inline(row['result'])}</p>"
        f"<p><strong>Done when:</strong> {inline(row['done_when'])}</p>"
        f"<p><strong>Notes:</strong> {inline(row['notes']) or '—'}</p>"
    )


if __name__ == "__main__":
    if len(sys.argv) != 3:
        sys.exit("usage: load_tracker.py <site> <tasks.csv>")
    main(sys.argv[1], sys.argv[2])
