---
name: finish-task-group
description: Close a Welcome Aboard task group (a phase of docs/PLAN.md section 8). Before the PR: prove it works on the live system, review the group diff once, update the tracker, tasks and rules. After the merge: sync main and clean up the worktree. Use when a group's tasks are done or its PR is merged.
---

# Finish a task group

## Before the PR

1. **It works live.** Show each task's "Done when" (`docs/PLAN.md` section 8) on the live system: commands with their
   output, Activepieces run ids, screenshots. For anything a reviewer clicks (ERPNext forms, Telegram buttons,
   Activepieces runs), walk the path yourself or ask the user to, and say which. If a check fails, the group is not
   done: fix it first.
2. **Exports are in git.** Fixtures are exported from the `welcome_aboard` app and flows to `activepieces/flows/`;
   review both diffs.
3. **Review once**, on the group diff (`git diff main...HEAD`, plus the `welcome_aboard` repository if it changed):
    - the `security-reviewer` agent if the group touched the decision or linking API, permissions, the Workflow, flows,
      webhooks, secrets, compose files, Caddy or the host;
    - `/code-review` for correctness.

   Show all findings as one numbered list. The user picks; fix the picked ones in one commit; write the rest to the
   group's section in `tasks/todo.md`.
4. **New keys in `.env.example`** (`git diff main...HEAD -- .env.example`): tell the user which keys to add to `.env`,
   why, and how to generate them. Never edit `.env`.
5. **Tracker.** For each task, tell the user which status to set in ERPNext Projects and what to note: what was done,
   how it was checked (the evidence from step 1), what changed in the plan. Reviewers read the tracker without the
   author. Until ERPNext is up, update the task list in `docs/PLAN.md`.
6. **`tasks/todo.md`:** tick the group's items; open items stay in its section.
7. **`tasks/lessons.md`:** move stable rules into `CLAUDE.md` (own commit); keep the new ones.
8. Run the `pr-description` skill. Push and open the PR only with the user's OK.

## After the merge

9. In the main checkout: `git switch main && git pull --ff-only`.
10. `tasks/todo.md`: mark the group merged (PR number, merge commit).
11. Worktree: check `git -C <worktree> status --short` is empty, the branch is in `git branch --merged main`, and
    `<worktree>/tasks` is the link, not its own folder (merge its notes into the main `tasks/` first). Then remove the
    worktree and the branch with the user's OK.
