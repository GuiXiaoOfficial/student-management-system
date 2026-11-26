# 学生管理系统 v1.0.0

面向课程设计的 Java Swing 桌面应用，使用 JDBC 连接 MySQL。系统覆盖学生和教学基础数据维护、三角色权限控制、成绩管理与统计分析。

## 功能与权限

| 功能 | 管理员 ADMIN | 教师 TEACHER | 学生 STUDENT |
| --- | --- | --- | --- |
| 班级、学生、教师、课程和授课安排 | 完整管理 | 只读本人教师档案及授课安排 | 只读本人学生档案 |
| 用户账号 | 创建、编辑、启停、重置密码和删除 | — | — |
| 成绩查询 | 全校 | 本人授课范围 | 本人 |
| 成绩录入与修改 | 全校 | 本人授课范围 | — |
| 成绩删除 | 二次确认后删除 | — | — |
| 成绩统计 | 全校、分组与个人 | 本人授课范围，可筛选个人 | 本人 |

成绩可按学号、姓名、班级、课程、教师、学期和分数范围组合查询。统计支持班级、课程、学期和分数区间，并展示班级均分、课程均分、成绩分布和及格率图表。成绩范围为 0–100 分，60 分及格。详细统计口径见 [数据库设计](docs/database-design.md)。

## 技术栈与系统架构

应用使用 Java 21、Swing、JDBC、MySQL、BCrypt 和 JFreeChart。Maven 用于构建，JUnit 5 用于自动化测试。

```text
Swing 界面 → Service 会话、权限与业务规则 → DAO 参数化 SQL → JDBC / MySQL
```

登录、查询和更新在后台执行，界面在 Swing 事件调度线程刷新。成绩的教师与学生范围由登录会话确定。[架构说明](docs/architecture.md)

## 运行环境

| 组件 | 要求 |
| --- | --- |
| Java | JDK 21，配置好 `java` 命令，使用图形桌面环境 |
| MySQL | MySQL 8.4，应用运行时须能连接数据库 |
| Maven | 从源码构建使用 Maven 3.9.16。直接运行 Release 的 JAR 只需 Java 和 MySQL |

## 数据库初始化与升级

### 首次安装

1. 启动 MySQL。使用具有相应权限的数据库管理账号连接客户端，`--password` 会在终端提示输入密码。

   ```sh
   mysql --user=root --password --default-character-set=utf8mb4
   ```

2. 创建空的 `sms_db`，从项目目录导入 [schema.sql](schema.sql)。在图形数据库客户端中也可打开并执行同一文件。

   ```sql
   CREATE DATABASE sms_db CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
   SOURCE schema.sql;
   ```

3. 为应用创建单独的 MySQL 账号，例如 `sms_app`，设置独立密码，只授予其 `sms_db` 上的 `SELECT`、`INSERT`、`UPDATE`、`DELETE` 权限。账户的主机部分应与实际连接来源相符。建表或迁移由数据库管理账号完成。

### 从旧库升级

第二阶段旧库的 `sys_user` 如果缺少 `enabled` 列，由具备 `ALTER` 权限的账号在确认目标库后执行一次 [001-user-enabled.sql](migrations/001-user-enabled.sql)。迁移默认启用旧账号，保留密码哈希与档案关联。已含该列的库或使用当前脚本新建的库可直接配置应用。启动和测试流程不会执行初始化或迁移。

## 连接配置与首个管理员

1. 将 [db.properties.example](db.properties.example) 复制为 `db.properties`，以 UTF-8 保存。填写数据库地址、应用用户名和密码。默认示例连接 `127.0.0.1:3306/sms_db`，本地真实配置由 Git 忽略。
2. 将下载的可执行 JAR 放在 `db.properties` 所在目录。如果数据库尚无管理员，在该目录启动初始化窗口。

   ```sh
   java -jar student-management-system-1.0.0.jar --init-admin
   ```

   自行设置用户名和密码。密码至少 12 个字符，UTF-8 编码最多 72 字节。随后关闭初始化流程并使用正式入口登录。

3. 日常启动使用以下命令。管理员可在「用户账号管理」绑定已有教师、学生档案。

   ```sh
   java -jar student-management-system-1.0.0.jar
   ```

## 从源码构建

在项目根目录执行以下命令。单元测试使用模拟 JDBC 和临时文件。

```sh
mvn clean test
mvn package
java -jar target/student-management-system-1.0.0.jar
```

从源码产物初始化管理员时，在最后一条命令的 JAR 路径后添加 `--init-admin`。Maven 打包生成的 JAR 包含运行依赖。

## 项目目录

```text
src/main/java/edu/nuist/sms/  应用入口及实体、DAO、Service、UI、配置和工具
src/test/java/              JUnit 测试及模拟 JDBC
docs/                       需求、架构与数据库设计
migrations/                 旧数据库迁移脚本
schema.sql                  新数据库建表脚本
db.properties.example       本地连接配置模板
pom.xml                     Maven 构建配置
AGENTS.md                   开发规范
```

## 项目文档与许可

- [课程设计需求](docs/requirements.md)
- [系统架构](docs/architecture.md)
- [数据库设计](docs/database-design.md)
- 项目源码采用 [MIT 许可](LICENSE)，整合 JAR 的依赖分别适用各自的 [第三方许可证](THIRD-PARTY-NOTICES.md)。
