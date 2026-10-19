# 校园图书借阅系统 Campus Library Lending System

JDK 21 / Maven / Java CUI。单机图书管理员办理登记、查询、借书和还书。
A local, menu-driven library system for one trusted member of staff.

## Assignment 2 extension / 作业二扩展

同一项目保留作业一的 JSON 命令行模式，并增加 Swing 图形模式和内嵌 Apache Derby 数据库。图形模式的数据存放在 `data/campus-library-db`；首次启动自动建库和建表，无需启动数据库服务。`--gui --demo` 使用独立的 `data/demo-library-db`，只在全新数据库中添加演示记录。

The same project keeps the Assignment 1 JSON CUI and adds a Swing interface backed by embedded Apache Derby. GUI data is stored in `data/campus-library-db`. Tables are created on first launch, without a database server. `--gui --demo` uses a separate demo database and seeds it only when it is empty.

```text
mvn clean verify
java -jar target/campus-library.jar --gui
java -jar target/campus-library.jar --gui --demo
java -jar target/campus-library.jar --gui --db=data/my-library-db
java -jar target/campus-library.jar --check-db --db=data/my-library-db
```

IDEA 中可选共享配置 `Campus Library GUI` 或 `Campus Library GUI Demo`，Project SDK 设为 JDK 21。GUI 包含概览、读者、图书副本、借还历史和逾期页面。读者列表可点选后更新联系方式；图书副本可点选填入借阅编号；借阅历史可点选填入归还编号。界面显示的列表由 Derby 查询，所有修改经 `LibraryService` 校验并在同一事务中写入数据库。

In IDEA use the shared GUI run configurations with JDK 21. Select a member or copy to fill the corresponding action fields. The GUI queries Derby for displayed records and passes all changes through `LibraryService`. Registration, contact updates, copy creation, borrowing and returning are five separate SQL write paths. Member listing, catalogue search, member history and overdue listing are distinct SQL read paths.

旧 JSON 资料不会自动复制到新数据库。这样可以防止误将演示资料并入正式数据；若需要迁移，先保留原 JSON 备份，再按真实记录在 GUI 中录入。

Existing JSON records are not silently imported into the new database. Keep a backup before manually re-entering any records that should be transferred.

作业二使用 `junit:junit:4.13.2` 和 JUnit Vintage 来运行新增的 Derby 测试；作业一原有的 JUnit 5 测试同时保留。内嵌 Derby 版本 10.17.1.0 适配 JDK 21。`docs/ASSIGNMENT2_DESIGN.md` 记录需求、架构、SQL路径、验证和仍需学生完成的材料。

The new Derby tests use JUnit 4.13.2 through the Vintage engine, alongside the existing JUnit 5 suite. Derby 10.17.1.0 supports Java 21. See `docs/ASSIGNMENT2_DESIGN.md` for architecture and verification.

## 在 IntelliJ IDEA 中运行 Run in IntelliJ IDEA

1. 打开此 PDM 文件夹或 pom.xml，以 Maven 项目加载。Project SDK 选择 JDK 21。
   Open PDM or its pom.xml as a Maven project, with Project SDK set to JDK 21.
2. 等待 Maven 依赖加载，运行 `src/main/java/cn/cjlu/library/Main.java`。
   Wait for dependencies, then run `Main.main()`.
3. 也可选择共享配置 `Campus Library` 或 `Campus Library Demo`。
   Shared run configurations are provided for normal and demo use.
4. 运行时工作目录应为 PDM，字符编码为 UTF-8；不需要用户名和密码。
   Use PDM as the working directory and UTF-8 encoding. No credentials are required.

## 构建和测试 Build and test

在 PDM 根目录执行 / Run from the PDM root:

```text
mvn clean verify
java -jar target/campus-library.jar
```

或直接运行 / Or run with Maven:

```text
mvn compile exec:java
```

`mvn clean verify` 编译 JDK 21 源码、执行 JUnit 测试并生成含依赖的可执行 JAR。
`mvn clean verify` compiles for Java 21, runs JUnit tests and builds an executable JAR with dependencies.

首次构建需要联网。项目内的 `.mvn/maven.config` 和 `.mvn/settings.xml` 为本项目选择 HTTPS Maven Central，不修改本机 Maven 的全局设置。
The initial build needs internet access. The project-local Maven configuration selects HTTPS Maven Central without changing the machine's global configuration.

## 演示数据 Demo data

```text
java -jar target/campus-library.jar --demo
```

首次运行会在 `data/demo-library.json` 建立 2 位示例读者和 6 个图书副本；正式数据文件为 `data/library.json`，两个文件独立。
On first use, the demo creates two fictional members and six book copies in `data/demo-library.json`. Normal data lives separately in `data/library.json`.

已有演示文件会继续使用，不自动清空。要从全新数据演示，可以用一个尚不存在的自定义文件：
Existing demo data is retained. For a fresh demonstration, choose a new file name:

```text
java -jar target/campus-library.jar --demo --data=data/video-take-01.json
```

此文件名已使用时应换一个新文件名。示例联系人使用保留域名 example.com。
If that file already exists, choose another new name. Demo contacts use the reserved example.com domain.

## 菜单 Menu

- 1 注册读者 / Register member：姓名、联系方式；自动生成 M 编号。
- 2 添加副本 / Add copy：书名、作者；自动生成 B 编号。
- 3 查询 / Search：编号、书名或作者关键字，空输入显示全部。
- 4 借书 / Borrow：读者编号及副本编号；成功生成 L 编号。
- 5 还书 / Return：使用 L 借阅编号，不是 B 副本编号。
- 6 读者借阅 / Member loans：同时显示当前借阅和历史。
- 7 读者列表 / Members：查看编号、联系方式和在借数量。
- 8 逾期记录 / Overdue：按到期日排序。
- 9 数据概览 / Summary；0 退出 / Exit。

命令行输入中可用 `/cancel` 返回主菜单、`/exit` 退出。取消的表单不会保存半条记录。

In a CUI form, `/cancel` returns to the main menu and `/exit` quits without saving a partial record.

## 规则和存储 Rules and persistence

每位读者最多 3 条有效借阅，借期为 14 天。到期当天不算逾期，次日开始算逾期；归还后保留记录。同名图书可以有多个实体副本，同一副本最多一条有效借阅。
A member may have at most three active loans, each due fourteen days after borrowing. A loan becomes overdue the day after its due date. Return records remain in history. Copies of the same title are distinct, with at most one active loan per physical copy.

每次写操作先形成新的不可变快照，再写同目录临时文件并原子替换数据文件。保存成功后才更新运行中的状态；失败时提示错误。损坏的文件会阻止启动，原文件保留，需要人工从已知正常备份恢复；系统不自动生成备份，也不静默重置数据。
Each write prepares an immutable candidate snapshot, writes a temporary file in the same directory and atomically replaces the data file. Live state changes only after a successful save. Invalid data prevents startup and is retained for manual recovery from a known-good backup. The application does not create automatic backups or silently reset data.

适用于一个进程、小型数据集，JSON 文件上限 5 MB。不支持并发编辑、身份认证、罚款、预约或跨设备同步；不保证断电后的持久性。请勿同时运行两个实例写同一文件。
This is a single-process, small-dataset application with a 5 MB JSON limit. It excludes concurrent editing, authentication, fines, reservations and cross-device synchronisation, and does not claim power-loss durability. Do not run two writers against the same file.

## 项目结构 Structure

```text
src/main/java/cn/cjlu/library/
  Main.java             application startup and demo data
  ConsoleUI.java        menu, input and output
  LibraryService.java   borrowing rules and state commit
  LibraryState.java     immutable collections and integrity checks
  Member.java           member record
  BookCopy.java         physical-copy record
  Loan.java             loan record and date rules
  DataStore.java        persistence interface
  AbstractLibraryStore.java  common validated load/save template
  JsonFileStore.java    validated JSON and atomic replacement
  DerbyLibraryStore.java  embedded Derby schema, SQL queries and transactions
  LibraryGui.java       Swing screens and action handlers
  Inputs.java           shared input validation
src/test/java/cn/cjlu/library/
  LibraryServiceTest.java
  JsonFileStoreTest.java
  LibraryStateTest.java
  ConsoleUITest.java
  DerbyLibraryStoreJUnit4Test.java
docs/                   evidence, source excerpts and video guide
```

## 依赖 References

- Jackson 2.20.1: https://github.com/FasterXML/jackson/wiki/Jackson-Release-2.20.1
- JUnit 5.13.4: https://docs.junit.org/5.13.4/release-notes/
- Maven Surefire 3.5.4: https://maven.apache.org/components/surefire-archives/surefire-3.5.4/maven-surefire-plugin/usage.html
- Apache Derby 10.17.1.0: https://db.apache.org/derby/releases/release-10_17_1_0.cgi
- JUnit 4.13.2: https://junit.org/junit4/dependency-info.html

这些库用于 JSON 和测试；主要业务类的 AI 使用情况见 `docs/AI_USAGE.md`。
These libraries provide JSON support and testing. AI involvement in application code is recorded in `docs/AI_USAGE.md`.
