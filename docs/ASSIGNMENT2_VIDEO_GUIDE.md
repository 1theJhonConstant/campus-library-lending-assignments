# Assignment 2 recording plan

Keep the finished recording within 10 minutes. Jinhang Ye and Boyan Sun should
both speak and describe the work they actually performed. Use the demo database
and fictional contact details when recording.

| Time | What to show |
| --- | --- |
| 0:00–0:45 | Identify P49 and the Campus Library Lending System. Open Appendix A and explain the original Assignment 2 request and the AI-assisted Swing, JDBC and testing work. |
| 0:45–2:45 | Run **Campus Library GUI Demo** in IntelliJ IDEA. For a fresh recording database, use `java -jar target/campus-library.jar --demo --db=data/recording-01`. Register a demo member, use the Members and Catalogue handoff buttons, borrow a copy, open history and return the loan. Reopen with the same arguments and show the persisted return. |
| 2:45–3:45 | In IntelliJ, show `LibraryGui`, `LibraryDeskController`, `LibraryService`, `DataStore` and `DerbyLibraryStore`. Follow one Borrow action from Swing to the JDBC write. |
| 3:45–5:30 | Open `docs/assignment2-current-verification.txt` and show the failing and passing stale-contact test. Use `git show 1bdbc9d` to locate the fix and run the regression below. Explain what you observed and verified yourselves. |

```powershell
mvn "-Dtest=DerbyLibraryStoreJUnit4Test#staleBorrowDoesNotRevertAnExistingMembersContact" test
```

## 提交前

1. 两位成员分别体验流程和运行测试。根据各自实际观察，独立用英文完成 Word 第 1.2 和 2.2 节。
2. Appendix B 已按提供的比例填写两人各 50%。将其中标明来自作业一的职责更新为作业二实际完成的事项。报告封面列出了原 GitHub 仓库。提交前核对小组仓库中的版本及双方实际的提交记录。
3. 录制两人均有讲解的英文演示视频，核对 Appendix C 的四项内容，再勾选已满足的项目。
4. 将更新后的报告、视频和完整 `Project Code` 文件夹放在同一个 `P49_26365810_26366467.zip`。保留代码文件夹中的隐藏 `.git`。只上传最终 ZIP。
