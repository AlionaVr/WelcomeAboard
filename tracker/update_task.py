"""Apply tracker changes as the owner's ERPNext user, so the timeline shows the owner, never Administrator.

tracker/update.sh runs this with the bench's Python from sites/ (`bench execute` imports only installed apps).
Input: a JSON list with one change per task, for example
    [{"id": "T13", "status": ["Working", "Pending Review"], "assign": true, "comment": "Plan change: ..."}]
Each status is saved on its own, so the history shows the path; "Completed" needs "completed_on" (YYYY-MM-DD)
and records the owner as Completed By.
A task already on the path continues from its current status. A rerun skips what is already done. All changes commit together at the end, or none on an error.
"""

import json
import sys

import frappe
from frappe.desk.form import assign_to
from frappe.utils import get_fullname
from load_tracker import PROJECT, existing_tasks

STATUSES = {"Open", "Working", "Pending Review", "Completed", "Cancelled"}  # PLAN section 8
KEYS = {"id", "status", "assign", "comment", "completed_on"}


def main(site, owner, changes_path):
    with open(changes_path) as f:
        changes = json.load(f)
    frappe.init(site=site, sites_path=".")
    frappe.connect()
    try:
        if owner == "Administrator" or not frappe.db.exists("User", {"name": owner, "enabled": 1}):
            frappe.throw(f"TRACKER_OWNER must be an enabled user other than Administrator, not {owner!r}")
        projects = frappe.get_all("Project", filters={"project_name": PROJECT}, pluck="name")
        if len(projects) != 1:
            frappe.throw(f"expected one project {PROJECT!r}, found {len(projects)}; run tracker/load.sh first")
        tasks = existing_tasks(projects[0])
        frappe.set_user(owner)
        report = [apply(tasks, change, owner) for change in changes]
        frappe.db.commit()
    finally:
        frappe.destroy()
    print("\n".join(report))


def apply(tasks, change, owner):
    plan_id = change.get("id")
    if plan_id not in tasks:
        frappe.throw(f"no task with ID {plan_id!r}")
    if unknown := set(change) - KEYS:
        frappe.throw(f"{plan_id}: unknown keys {sorted(unknown)}")
    name, done = tasks[plan_id], []

    assigned = json.loads(frappe.db.get_value("Task", name, "_assign") or "[]")
    if change.get("assign") and owner not in assigned:
        assign_to.add({"doctype": "Task", "name": name, "assign_to": [owner]})
        done.append("assigned")

    path = change.get("status", [])
    if unknown := set(path) - STATUSES:
        frappe.throw(f"{plan_id}: unknown status {sorted(unknown)}")
    # Resume after the current status, so a rerun never walks the task back along its path.
    current = frappe.db.get_value("Task", name, "status")
    for status in path[path.index(current) + 1 :] if current in path else path:
        doc = frappe.get_doc("Task", name)
        if status == "Completed":
            if not change.get("completed_on"):
                frappe.throw(f"{plan_id}: Completed needs completed_on")
            doc.completed_on = change["completed_on"]
            # ERPNext never fills completed_by; its "On Task Completion" energy point rule reads it.
            doc.completed_by = owner
        doc.status = status
        doc.save()
        done.append(status)

    text = change.get("comment")
    comment = {"reference_doctype": "Task", "reference_name": name, "comment_type": "Comment", "content": text}
    if text and not frappe.db.exists("Comment", comment):
        frappe.get_doc("Task", name).add_comment("Comment", text, comment_by=get_fullname(owner))
        done.append("comment")

    return f"{plan_id}: {', '.join(done) or 'no change'}"


if __name__ == "__main__":
    main(*sys.argv[1:4])
