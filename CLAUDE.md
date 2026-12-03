# onboarding-access

Test assignment "Access Request": an access approval process ERPNext → Activepieces → Telegram → back to ERPNext.
Full requirements and review criteria: `docs/TASK.md`. Read it before any work on the task. The file is local-only (gitignored, the repository is public), so in a worktree read it from `/home/aliona/test-task/docs/TASK.md`. Never commit it or copy its full text into committed files.

**Product name: Welcome Aboard.** This is the user-facing name of the Telegram bot and of the app in ERPNext. Repository: github.com/AlionaVr/WelcomeAboard. `onboarding-access` is the technical name for the T3 project and identifiers.

## Language

- Talk to the user in **Russian**.
- Everything in the project is in **English**: code, comments, docs, commit messages, task tracker entries, ERPNext/Activepieces object names, bot texts unless the user decides otherwise.

## Stack

- Custom code is written in **Java**.
- ERPNext itself is Frappe (Python). Customizations inside ERPNext (DocTypes, Workflow, permissions, Server Scripts, a Frappe app) are done with ERPNext's own tools. Java is for services and tooling we own outside of ERPNext. If a piece of logic could live either in ERPNext or in a Java service, raise the trade-off with the user instead of choosing silently.
- Java, Maven and Gradle are not installed in the local WSL yet.

## Context

- The submission is links to live systems, not code. This repository keeps everything needed to reproduce and explain the system: deployment scripts, custom code, Activepieces flow exports, decision notes.
- Target environment: the provided VM, Ubuntu 22.04 with root. ERPNext and Activepieces are not run locally (WSL has ~7 GB RAM and no Docker).
- ERPNext is the source of truth, Activepieces is transport only. Request state must not live in Activepieces or Telegram.
- Edge cases are half of the grade (button pressed twice, stale message, wrong person presses the button, one of the systems is down, self-approval). For every step, consider what happens if it runs twice, does not run, or is run by the wrong person.
- Never commit secrets (bot token, ERPNext API keys, passwords). Only `.env.example`.
