# Single-window GUI redesign

These captures record the earlier left-navigation revision. The current version
uses a centered vertical main menu and a return button inside each module.

## 1. Fixed navigation and Catalogue

[Before](gui-redesign/01-navigation-before.png) · [After](gui-redesign/01-navigation-after.png)

The original tab strip placed navigation above the catalogue controls. The new
window keeps all five destinations on the left and highlights the active module.
The workspace groups copy entry, search and results into distinct areas. An
availability label and color make the result easier to scan before handing a
copy off to Loans. Switching pages preserves the typed draft and the applied
search. The first pair shows the same search for `Algorithms`.

## 2. Loan actions and history feedback

[Before](gui-redesign/02-history-before.png) · [After](gui-redesign/02-history-after.png)

The original layout placed borrowing, returns and history controls above a common
table and used a modal error for an unknown member. The new view gives borrowing
and returns separate forms and puts the history filter directly above its
results. Applying the unknown ID `M9999` shows correction guidance below the
field. The desk operator can still read the previous member's loan, `L0003`,
while correcting the input.

## Verification

- Ran `mvn -B -ntp clean verify` with JDK 21. All 49 tests passed, including
  the 11 JUnit 4 cases. There were no failures, errors or skips.
- Opened the packaged Swing app with default arguments and used all five
  destinations and the Overview shortcuts. Verified the selected navigation
  state, retained form drafts, and both handoffs to Loans.
- Registered a member, updated their contact, created a copy, searched,
  borrowed, rejected a duplicate loan and returned the copy. The successful
  operations refreshed the Overview counts, availability and history.
- Checked an invalid history ID, retained results, chronological overdue
  ordering and the visible buttons, fields and column headings at **940 × 620**.
  Reopened the app and verified the saved return, copy availability and contact
  from a separate JVM using the same Derby database.

[Overview](gui-redesign/03-overview.png) · [Loans at 940 × 620](gui-redesign/04-minimum-window.png)

The before/after images were rendered from running Swing components on the same
demo scenario, using a 1120 × 710 main frame. The baseline was commit `b98bf0e`.
Images show the window contents. The modal in the second baseline image is
positioned over the original window at its displayed location.

## Changed files

- `src/main/java/cn/cjlu/library/LibraryGui.java` contains the layout, navigation,
  renderers and view feedback.
- `README.md` and `docs/ASSIGNMENT2_DESIGN.md` describe navigation and the view
  responsibilities.
- `docs/AI_USAGE.md`, this evidence note and the screenshot folder document the
  redesign and verification.
