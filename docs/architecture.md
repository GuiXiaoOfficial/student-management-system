# 系统架构

## 一、运行结构

客户端使用 Swing，数据库服务器使用 MySQL。班级与学生管理的调用关系为 `UI → Service → DAO → JDBC → MySQL`。实体对象用于传递业务数据。

入口 `SmsApplication` 通过 Swing 事件调度线程创建 `MainFrame`。班级与学生页面通过 `SwingWorker` 在后台执行查询和写入，完成后回到事件调度线程刷新。其他模块显示占位内容。

## 二、包结构

| 包 | 职责 | 第一阶段内容 |
| --- | --- | --- |
| `edu.nuist.sms` | 程序入口 | `SmsApplication` |
| `edu.nuist.sms.entity` | 业务实体 | `ClassInfo`、`Student` |
| `edu.nuist.sms.dao` | SQL 执行与结果映射 | 班级与学生 DAO |
| `edu.nuist.sms.service` | 业务校验、授权和事务 | 班级与学生服务、异常转换 |
| `edu.nuist.sms.ui` | Swing 界面与事件处理 | `MainFrame`、班级与学生页面、编辑对话框 |
| `edu.nuist.sms.config` | 本地配置和 JDBC 连接 | `DatabaseConfig`、`DatabaseConnection` |
| `edu.nuist.sms.util` | 通用工具 | 包声明 |

## 三、业务层设计

1. 登录服务按用户名查询账户，使用 BCrypt 验证密码。验证成功后，服务保存从账号记录取得的角色和关联身份。
2. 服务按登录身份校验业务权限和输入。DAO 将教师或学生的身份条件绑定到 SQL，界面只传递业务参数，例如请求修改的成绩和授课安排编号。
3. 模糊查询和组合查询由 DAO 使用 `PreparedStatement` 绑定参数。搜索词中的通配符按查询规则处理，动态排序字段从白名单选择。
4. 多步写入由服务控制事务。DAO 使用 try-with-resources 管理语句和结果集，连接由持有连接的一方负责关闭。
5. 界面将耗时查询交给后台线程，结果回到事件调度线程更新。服务将校验失败或数据库错误转换为可显示的信息。

班级与学生模块已采用参数绑定、资源自动关闭、后台执行和异常转换。身份授权及成绩相关事务仍处于设计阶段。
