# Review script

The steps in the order a reviewer runs them, each with what you should see. Links and logins are in the [README](../README.md); passwords are in the submission message. About 15 minutes.

Use two browser windows: a normal one for `manager-a` and a private one for `employee-a`. One window holds one logged-in user, so check the initials on the avatar (top right: MA or EA) before each step: a request filed from the wrong window goes to another approver. If someone else is reviewing at the same time, use `manager-b` and `employee-b` instead.

## 0. Connect Telegram (once, 1 minute)

1. Log in to ERPNext as `manager-a`. Open **Connect Telegram** (a shortcut on the Welcome Aboard workspace, or `/app/connect-telegram`).
2. Press the button: the bot opens in Telegram. Press **Start**.

You should see the bot reply that your Telegram is now linked to Manager A. From now on, approval requests for `manager-a` come to your Telegram.

If you skip this step and file a request first, nothing is lost: the request shows "Waiting: the approver has not connected Telegram", and the message arrives as soon as you connect.

## 1. Access

Open ERPNext, Activepieces, the bot and the tracker from the README links. All four open over HTTPS without browser warnings; ERPNext, Activepieces and the tracker ask you to log in first.

## 2. Approve from Telegram

1. Log in as `employee-a`: you land on **My Access Requests**. Press **New Access Request**. The employee is already filled in; pick a request type, one or more services with an access level, a "Needed by" date and a reason. Save, then **Submit**.
2. In ERPNext the request shows **Pending Approval**, the approver is Manager A, and the Telegram status says the message was sent.
3. Within a few seconds your Telegram gets the request with **Approve**, **Reject** and **Open in ERPNext**.
4. Press **Approve**.

You should see:

- a short toast "Approved ✅";
- the message edited: a line "✅ Approved by you · <time>" at the end, the decision buttons gone, "Open in ERPNext" still there;
- in ERPNext (reload as `employee-a`): status **Approved**, Decided by Manager A, channel Telegram, and the history (timeline) shows the change made by Manager A, not by a system user.

## 3. Reject from Telegram

Repeat step 2 with a new request and press **Reject**. The toast says "Rejected ❌", the message ends with "❌ Rejected by you · <time>. Reply to this message to add a reason (optional).", and ERPNext shows **Rejected**.

Reply to that message with a short reason (Telegram: swipe the message or right-click → Reply). The bot answers "Reason saved for ACR-…", and the request in ERPNext shows it in **Decision Comment**, changed by Manager A in the history. A reply to an approved request's message gets "Only the person who rejected a request can add a reason, by replying to its message." and changes nothing.

## 4. Permissions (as `employee-a`)

- The **My Access Requests** shortcut opens the Access Request list. It shows only the requests `employee-a` filed.
- `employee-a` has no Approve or Reject on any request, including their own.
- Opening another user's request by its URL is refused. Copy the address of a request filed by another employee from the `manager-a` window (their request list shows everyone's requests) and open it in the `employee-a` window: you get "Not permitted … Insufficient Permission for Access Request ACR-…".

`manager-a` sees every request (they are also the dashboard viewer). An approver without the manager role sees only the requests they filed or must decide.

## 5. Press the button a second time

File a new request as `employee-a`, then tap **Approve** twice quickly in Telegram.

You should see one decision only. The second tap answers with the current status, for example "✅ Approved by you · <time>", and changes nothing. The request history has one approval.

## 6. Open an old message

Scroll up to the message from step 2 or 3. It shows the final status and has no decision buttons; "Open in ERPNext" opens the request.

Other ways a message gets old, each updates the message in Telegram:

- As `employee-a`, **Cancel** a pending request in ERPNext: the message shows "🚫 Cancelled by the requester".
- As `manager-a`, approve a pending request in ERPNext instead of Telegram: the message shows "✅ Approved in ERPNext by …".

## 7. The manager's view

As `manager-a`, open the **Welcome Aboard** workspace. You should see:

- under **Access requests**, number cards **Pending Now**, **Overdue Pending**, **Approved (Last 30 Days)**, **Rejected (Last 30 Days)**, **Expired (Last 30 Days)** and **Avg Hours to Decision (Last 30 Days)**;
- charts **Requests per Week**, **Request Status Split** and **Avg Hours to Decision per Week**;
- under **Telegram delivery**, number cards **Waiting for Telegram Link**, **Delivery Failed (Last 7 Days)** and **Delivery Stuck**: messages whose approver has not connected Telegram, sends that failed, and sends waiting more than 10 minutes past their next try;
- shortcuts **Awaiting My Decision**, **Pending Requests (Oldest First)**, **Connect Telegram** and **Access Services**.

Clicking a card opens its list with the card's filters: the request list, or for the Telegram delivery cards the message outbox (Access Request Notification). As `employee-a` the workspace is not in the sidebar.

## 8. Activepieces

Open Activepieces from the README link: it goes to sign-in. Log in with the read-only reviewer account; after login the flows' project opens. Edit buttons stay visible, but the server refuses every change. The two flows:

- **WA-1** (ERPNext → Telegram) sends and edits messages and returns Telegram's answer to ERPNext.
- **WA-2** (Telegram → ERPNext) receives button presses and `/start`, calls ERPNext and answers the press.

Under **Runs** each of your presses is one WA-2 run. "Already decided" and other refusals end green: they are business answers, not failures.

## 9. Tracker

Open the tracker link from the README as `manager-a`: the saved report **Welcome Aboard tasks in plan order**. Read the tasks top to bottom: phases P0 to P8 in the order of work. A task added to the plan later comes last; its **Parent Task** shows its phase. Open a task for its Result, Done when and Notes, its comments and its history. Comments that start with "Plan change:" mark where the plan changed and why; the edge-case tasks in P5 carry the evidence of each case.

## Optional: failures

These are shown in the tracker (P5) rather than asked of you, because they need a system stopped or a long wait:

- ERPNext down while you press: the toast says Welcome Aboard is temporarily unavailable and asks to check the message in a minute; the buttons stay, and the admin gets an alert.
- Activepieces or Telegram down when a request is submitted: ERPNext retries and the message arrives later; after too many failures the request shows the delivery problem and the admin is notified.
- A request nobody decides expires at its deadline, and its message shows "Expired". The approver gets one reminder before that, as a reply to the approval message.

The evidence is in the comments of tracker tasks **T27 System failures** (the first two) and **T26 Deadline expiry and reminders** (the last). On the live system a request expires 72 hours after it is submitted (earlier if its "Needed by" day ends first) and the reminder comes after 24 hours, so expiry cannot be tried during the review; T26 shows it with a short timeout.
