# 演示视频思路 Video demonstration plan

建议 4 至 5 分钟。以下为演示安排，视频尚未录制。使用一份新命名的演示文件，每次录制前先确认编号。
Suggested duration: four to five minutes. This is a plan, not a recorded video. Use a newly named demo file and check the generated IDs before recording.

## 0:00–0:35 项目与环境 Project and environment

展示 IDEA 中的 PDM、pom.xml 的 Java 21 设置、Main 入口和项目目录。说明管理员是唯一直接使用者，不需要账号登录。
Show PDM in IDEA, the Java 21 setting in pom.xml, the Main entry point and the source folders. Explain that the librarian is the direct user and no login is required.

示例解说：“系统管理的是实体副本。同一书名可以有多本，每本用不同的 B 编号区分。”
Suggested narration: “The system manages physical copies. Several copies can share a title, but each has its own B identifier.”

## 0:35–1:15 登记和查询 Registration and search

运行 Main，参数 `--demo --data=data/video-take-01.json`，工作目录 PDM。菜单 7 显示 M0001 和 M0002；菜单 3 输入 Java，展示两个同名副本。用菜单 1 新增演示读者，再用菜单 2 新增一本图书。
Run Main with `--demo --data=data/video-take-01.json` and PDM as the working directory. Show M0001/M0002 with menu 7 and the two Java copies using menu 3. Register a fictional member and add a copy with menus 1 and 2.

## 1:15–2:15 借阅与错误路径 Borrowing and rejection

菜单 4：M0001 借 B0001，记录生成的 L 编号和到期日期；再次尝试 M0002 借 B0001，展示拒绝提示。然后让 M0001 借 B0002 和 B0003，尝试借 B0004，展示 3 本上限。
Use menu 4 for M0001/B0001 and show the loan ID and due date. Attempt M0002/B0001 to show the duplicate-copy rejection. Borrow B0002 and B0003 for M0001, then attempt B0004 to demonstrate the three-loan limit.

## 2:15–3:00 归还与重启 Return and restart

菜单 5 归还 L0001；菜单 6 查看 M0001 的历史；再次归还 L0001 显示拒绝。退出后用相同参数重启，展示记录仍在、B0001 可借。
Return L0001 with menu 5, inspect history with menu 6 and try returning it again. Exit and restart with the same arguments to show persistence and the available copy.

## 3:00–4:00 关键代码和测试 Code and tests

展示 LibraryService.borrow、commit、JsonFileStore.save，以及 LibraryServiceTest 的日期边界和失败保存测试。运行测试，展示实际测试汇总。到期测试使用固定 Clock，无需修改电脑系统日期。
Show LibraryService.borrow, commit, JsonFileStore.save, and the date-boundary and failed-save tests. Run the tests and show their actual summary. The date tests use a fixed Clock, without changing the computer's date.

## 4:00–4:30 设计取舍与结束 Trade-offs and closing

说明 ConsoleUI、LibraryService、DataStore 分工；指出 JSON 适合小型单机项目，不支持并发写入。简述 AI 参与范围和自己实际检查、理解或修改的内容，按真实分工由两位成员分别讲解。
Explain the separation of UI, rules and storage, and the single-process limit of the JSON approach. Briefly state AI involvement and the work each student actually reviewed, understood or changed. Both members should speak according to their real contributions.

录制提示：放大编辑器字体；只拍 IDEA 与运行输出；使用虚构演示联系人；出现错误时解释检查条件，不剪辑成从未发生过错误的开发记录。
Recording tips: enlarge the editor font, show IDEA and program output, use fictional contacts, and explain validation failures rather than presenting a fabricated development history.
