# 学生管理系统

面向课程设计的 Java Swing 桌面应用，采用 Swing 客户端直连 MySQL 的 C/S 架构。

## 一、第一阶段进度

- 已搭建 Maven 工程、分层包结构和 Swing 主窗口。
- 「班级管理」支持按编号或名称模糊查询和增删改。「学生档案」支持按学号、姓名、班级组合查询和增删改，班级通过下拉框选择。
- 已提供七张表的 MySQL 建表脚本、本地数据库配置模板和 JDBC 连接工具。窗口可在数据库不可用时打开并显示查询错误，业务操作需要可用的 MySQL。单元测试使用临时文件和模拟 JDBC。
- 三角色登录、权限控制、教师与课程维护、授课安排、成绩管理和统计图表仍待实现。

## 二、构建与启动

开发环境为 JDK 21、Maven 3.9.16、MySQL 8.4.13、VS Code 和 Git。在项目根目录执行以下命令。

```powershell
mvn clean test
mvn package
mvn compile exec:java
```

如果终端找不到 `mvn`，可用 PowerShell 的 `&` 调用 Maven 安装目录下 `bin\mvn.cmd` 的完整路径。打包产物为 `target/student-management-system-0.1.0-SNAPSHOT.jar`，窗口通过上面的 Maven 命令启动。

## 三、本地数据库配置

需要使用 JDBC 工具时，在项目根目录复制示例文件。

```powershell
Copy-Item db.properties.example db.properties
```

以 UTF-8 保存 `db.properties`，保留示例中的连接地址 `jdbc:mysql://127.0.0.1:3306/sms_db` 和用户名 `sms_app`，填写本地密码。该文件由 Git 忽略。应用从工作目录读取该文件，密码中的反斜杠等字符遵循 Java Properties 转义规则。

数据库初始化由人工操作。审核 [schema.sql](schema.sql) 后，由具备建表权限的账号在空的 `sms_db` 中导入。另行配置 `sms_app` 账号的访问权限。脚本仅选择目标库和创建表，应用、构建和测试流程均不会执行它。

## 四、项目文档

- [开发规范](AGENTS.md)
- [课程设计需求与实现进度](docs/requirements.md)
- [系统架构与包结构](docs/architecture.md)
- [数据库设计与权限约束](docs/database-design.md)
