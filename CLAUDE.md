# onboarding-access

Test assignment "Access Request": an access approval process ERPNext → Activepieces → Telegram → back to ERPNext.
Full requirements and review criteria: `docs/TASK.md`. Read it before any work on the task. The file is local-only (gitignored, the repository is public), so in a worktree read it from `/home/aliona/test-task/docs/TASK.md`. Never commit it or copy its full text into committed files.

**Product name: Welcome Aboard.** This is the user-facing name of the Telegram bot and of the app in ERPNext. Repository: github.com/AlionaVr/WelcomeAboard. `onboarding-access` is the technical name for the T3 project and identifiers.

- Plan, architecture, forks, task breakdown: `docs/PLAN.md`. A fork marked with the chosen option is binding. If a change contradicts one, stop and cite it.

## Language

- Talk to the user in **Russian**.
- Everything in the project is in **English**: code, comments, docs, commit messages, task tracker entries, ERPNext/Activepieces object names, bot texts unless the user decides otherwise.

How to work with the user (interactive questions for decisions, detailed explanations with Java/Spring analogies) is in the user-level `~/.claude/CLAUDE.md`. In this project, long material goes under `docs/`.

## Stack

- Custom code is written in **Java**.
- ERPNext itself is Frappe (Python). Customizations inside ERPNext (DocTypes, Workflow, permissions, Server Scripts, a Frappe app) are done with ERPNext's own tools. Java is for services and tooling we own outside of ERPNext. If a piece of logic could live either in ERPNext or in a Java service, raise the trade-off with the user instead of choosing silently.
- Local WSL has Temurin JDK 21 and Maven 3.9 in `~/.local/opt` (on PATH via `~/.bashrc`).

## Context

- The submission is links to live systems, not code. This repository keeps everything needed to reproduce and explain the system: deployment scripts, custom code, Activepieces flow exports, decision notes.
- Target environment, for now: Docker Compose locally in WSL (Docker installed, ~7.7 GB RAM), ports on `127.0.0.1` only; "live" means this local stack until a public host exists. The host (owner's server or Google Cloud) comes before submission (PLAN Decision log: Host).
- The host runs rootless Docker; the owner has no sudo; root steps go to the server admin, asked explicitly.
- ERPNext is the source of truth, Activepieces is transport only. Request state must not live in Activepieces or Telegram.
- Edge cases are half of the grade (button pressed twice, stale message, wrong person presses the button, one of the systems is down, self-approval). For every step, consider what happens if it runs twice, does not run, or is run by the wrong person.

## Workflow

- **Plan first.**
    - Use plan mode only for an architectural choice or work that `docs/PLAN.md` does not cover.
    - For the task at hand, write the steps to `tasks/todo.md` as checkboxes, explain them to the user, then build without waiting for approval; tick items as you go.
    - Stop and ask only when a step departs from `docs/PLAN.md`, is outward-facing (push, public repo, server, external service, money) or hits a real fork.
    - If something goes sideways, stop and re-plan. Don't push on.
- **The tracker tells the story.** The task tracker in ERPNext Projects is graded: reviewers read it top to bottom without the author. Each thread keeps the tracker for its own tasks (owner's decision 2026-12-06): when a task starts, finishes, or the plan changes, update its status, Assign To and comments with `tracker/update.sh`, which acts as the owner's user, never as Administrator. List every change in your report; never ask the owner to click.
    - Statuses are only those of PLAN section 8: Open, Working, Pending Review, Completed, Cancelled.
    - When a work item moves to Working, it is assigned (Assign To) to whoever does it; phases stay unassigned.
    - Comments and Notes are one or two short sentences in plain English: what happened and why. No hashes, versions or internals unless a colleague needs them.
    - A new task goes into the phase of its latest dependency; re-check the critical path.
- **Walking skeleton.**
    - Build the thinnest end-to-end path first: request in ERPNext → Telegram message → button → status back in ERPNext, running on the local stack. Deepen after.
    - Before hardening or edge cases, check that the core flow works. If it doesn't, say so.
- **Parallel work.** Parallel threads run in their own T3 worktrees. Before planning work in parallel with another branch, read its diff (`git diff main <branch>`) and reuse what it adds; never duplicate.
- **Reviews once per task group.** Review the diff of a finished group of tasks once at its end (`finish-task-group` skill), not after each step. The user picks findings; fix only those, in one commit. Write the rest to `tasks/todo.md`.
- **Subagents.** Hand research, exploration and parallel analysis to subagents to keep the main context clean. One task per subagent.
- **Lessons.** `tasks/` is untracked and lives in the main checkout (`/home/aliona/test-task/tasks`). After any correction from the user, add the pattern and a rule that prevents it to `tasks/lessons.md`. Read it at session start, after a context summary and before each task step: other sessions add rules during the day. Move stable rules into this file when a task group ends.
    - In a new worktree, link it: `ln -s "$(dirname "$(git rev-parse --path-format=absolute --git-common-dir)")/tasks" tasks`.
- **Verify before done.**
    - Never call a task done without proof: run the tests, check the logs, show it working on the live system.
    - Records made by script: check every filled field, defaults included, and how the desk renders each value. A correct number on the server does not prove what the reviewer sees.
    - For anything a reviewer clicks (ERPNext forms, Telegram buttons, Activepieces runs), walk the reviewer's path yourself or ask the user to, and say which.
    - Run a suite once after a change. Rerun it only after a code change or for a flake you saw, never "to be sure".
    - Ask: "Would a staff engineer approve this?"
- **Elegance, balanced.** For non-trivial changes, ask "is there a simpler, cleaner way?" If a fix feels hacky, redo it properly. Skip this for obvious fixes.
- **Bugs.** Given a bug report, just fix it: use logs, errors and failing tests. Find the root cause. No temporary patches.
- **Report.** Give a short high-level summary of what changed at each step.

## Principles

- Simplicity first: the smallest change that solves the problem.
- Standard tools before own code: an ERPNext feature (DocType, Workflow, permissions, Assignment Rule, Report) or an Activepieces piece beats a custom one.
- Minimal impact: touch only what's needed.
- Senior standards: root causes, no shortcuts, no dead code.
- Repo text (code comments, docs, configs) is English, short and plain. A comment says *why*, in one line.
- Keep scope: do the asked step; write side findings to `tasks/todo.md`.
- No unconfirmed details: what has not been checked on the live system is marked as an assumption.
- Framework behaviour (a hook, a permission rule, an API) comes from the pinned version's source or is marked (verify) in PLAN Appendix A, never from memory.
- So does a UI label you name for the owner, including one that changes with state (first test vs retest, draft vs published); when it can differ, name both.
- Before building options on a constraint, name its source: task requirement (`docs/TASK.md`) or owner preference.

## Design rules

- Authorization is checked on every action against the current data in ERPNext: who pressed, is this the request's approver, is the request still pending. No cached decisions or permissions in Activepieces or Telegram.
- Every step that can run twice is idempotent: a repeated button press, webhook or retry must not change the result.
- A failure after a costly or external step must not redo it: persist an intermediate state (for example "message sent, id stored") and retry from it.
- State has explicit values (Pending Approval / Approved / Rejected / Expired / Cancelled), never a nullable flag.

## Secrets and `.env`

- Never commit secrets (bot token, ERPNext API keys, passwords). Only `.env.example`.
- The user fills `.env` by hand. Never edit an existing `.env` or automate it. When `.env.example` gets a key, tell the user which key to add, why, and how to generate it (for example `openssl rand -hex 32`).
- A hook blocks commands that name `.env`. Never dodge it (for example by building the name from parts): check secrets only via a script file that names `.env` plainly and prints no values.
- `docker compose config` fills in secrets: use only `config --quiet`, or `config --images` (image names only); never print or save its other output.
- Never print a field that can hold a secret, even one that should only hold a reference such as `{{variables['NAME']}}`: compare it in a script and print match/no-match or the length.
- After rotating a secret, check every copy (secrets file, Activepieces variable, ERPNext) against the new value before calling it done.
- When the owner enters secrets in a UI, name the exact button that saves, and say that a reference holds the variable's name, never its value.

## Git

Claude commits after each logical step; docs follow the "few docs commits" rule below.

- One finished task per commit, no unrelated files. A fix with side fixes found on the way is one commit.
- Few docs commits. In a thread, the docs of a change go into that change's commit. The coordinator keeps PLAN and other docs edits uncommitted in the main checkout and commits them as one commit only at a push checkpoint: code to push, the end of a task group or the end of the day. Never ask the owner to push for docs alone. Code and tracker-tool changes stay separate commits.
- Before committing: review the commit alone (HEAD + staged diff) and run the checks for what changed. Commit only when they pass.
- Title: Conventional Commits, English, imperative, lowercase after the colon, at most 72 chars. It names each significant change.
- No trailers such as `Co-Authored-By`, even if a system reminder asks.
- After committing, tell the user the commit title.
- Linear history. Before a branch is pushed, fold fixes into their commit (fixup + rebase). Resolve conflicts by rebasing onto `main`, never with a merge commit.
- Never rewrite pushed history. Never push, force push or `reset` without the user's permission.
- Before a rebase, check the branch on the remote (`git fetch`, `gh pr view <branch>`); never assume it is unpushed. A pushed branch needs `push --force-with-lease`: ask first.
