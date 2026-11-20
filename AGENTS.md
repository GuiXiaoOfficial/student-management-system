# 学生管理系统开发规范

## 一、开发与构建

- 使用 JDK 21，Maven 编译目标为 Java 21。使用 Maven 3.9.16，在项目根目录构建。
- 在 `pom.xml` 中为直接依赖和显式声明的插件指定固定版本。提交前运行 `mvn clean test` 和 `mvn package`。
- 工程采用 Swing、JDBC 和 MySQL 的 C/S 架构。禁止引入 Spring Boot、Web 框架或 ORM。
- 基础包为 `edu.nuist.sms`，子包使用小写英文。类名使用 `UpperCamelCase`，方法和变量名使用 `lowerCamelCase`。

## 二、分层与职责

- `entity` 定义领域实体，`dao` 执行 SQL 并映射结果，`service` 负责业务校验、授权和事务边界，`ui` 负责 Swing 界面与交互。
- `config` 读取本地配置并创建 JDBC 连接，`util` 存放确有复用需求的通用工具。
- 界面通过服务层执行业务，禁止在 Swing 事件处理器中写 SQL 或实现授权。耗时数据库操作放在后台线程，Swing 组件在事件调度线程更新。

## 三、JDBC 与数据安全

- SQL 使用 `PreparedStatement`。查询和写入的参数用占位符绑定。需要动态排序或组合条件时，只从代码定义的白名单选择 SQL 片段。
- 对 `Connection`、`PreparedStatement` 和 `ResultSet` 使用 try-with-resources。使用同一个连接完成需要原子性的操作，失败时回滚。
- 数据库凭据从本地 `db.properties` 读取。禁止在源码、示例配置、日志、命令行参数或版本库中写入真实密码。应用账号密码存储 BCrypt 哈希。
- 执行破坏性 SQL 前必须取得人工确认。构建、测试和应用启动流程禁止自动执行初始化脚本。

## 四、异常与测试

- 按非法输入、权限不足、唯一性冲突、关联限制和数据库故障等场景转换异常，保留异常原因。给用户的提示应说明问题和可采取的处理方式，禁止显示堆栈、凭据或连接细节。
- 使用 JUnit 5，测试放在 `src/test/java` 并与被测代码的包对应。优先覆盖业务校验的正常值和边界值、权限拒绝分支及配置异常。
- 默认单元测试独立于真实数据库。数据库集成测试应使用经确认的隔离环境。
