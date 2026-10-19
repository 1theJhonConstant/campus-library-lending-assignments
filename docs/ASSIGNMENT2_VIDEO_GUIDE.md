# Assignment 2 video plan / 作业二视频思路

This is a proposed script, not a recording. Confirm the course's video time limit before filming; the sequence below fits about 4–5 minutes. Both students should explain only their actual design, coding and review work. Use fictional member data.

1. **0:00–0:35, continuity and structure.** Open the same PDM project in IDEA. Show the existing CUI and the new `AbstractLibraryStore`, its JSON and Derby subclasses, `LibraryService` and `LibraryGui`. State that both assignments share the campus library topic and business rules.
2. **0:35–1:35, GUI and persistent data.** Run `Campus Library GUI Demo`. Show the five tabs, two demo members and six copies. Register a new fictional member, change its contact, add a copy and search by title. Explain that the data is in embedded Derby, not the old JSON file.
3. **1:35–2:45, borrowing rules.** Select a member and copy, borrow, view history, attempt to borrow that same physical copy again and show the rejection. Return by loan ID. Restart the GUI with the same demo database and show the saved record and availability.
4. **2:45–3:35, database and tests.** Show `DerbyLibraryStore` schema/DAO methods and `DerbyLibraryStoreJUnit4Test`. Run `mvn clean verify` and show the real summary of 45 passing tests. Briefly explain the rollback test and overdue boundary test.
5. **3:35–4:25, Git and honest AI record.** Show `git log --oneline`, the changes in separate commits and `docs/AI_USAGE.md`. Explain that the current local commits are marked `Codex assisted work`. If the team later adds reviewed student commits and a GitHub link, show only their actual contributions. End with each student's own reflection.

Before recording, replace this script's timing and claims with the exact actions performed. Do not describe a GitHub repository, student-authored code, partner contribution or video as complete until it exists.
