# 第三方许可

学生管理系统自行开发的源码适用 [MIT 许可](LICENSE)。可执行 JAR 包含以下未修改的依赖组件，各组件沿用其上游许可。

| 组件 | 版本 | 许可与源码 |
| --- | --- | --- |
| MySQL Connector/J | 9.7.0 | [GPL v2 与 Universal FOSS Exception](https://github.com/mysql/mysql-connector-j/blob/9.7.0/LICENSE)，[对应源码](https://github.com/mysql/mysql-connector-j/tree/9.7.0) |
| JFreeChart | 1.5.6 | [LGPL 2.1 或更高版本](https://github.com/jfree/jfreechart/blob/v1.5.6/licence-LGPL.txt)，[对应源码](https://github.com/jfree/jfreechart/tree/v1.5.6) |
| jBCrypt | 0.4 | 源码文件头中的 ISC 风格许可，[Maven 源码包](https://repo.maven.apache.org/maven2/org/mindrot/jbcrypt/0.4/jbcrypt-0.4-sources.jar) |
| Protocol Buffers Java | 4.31.1 | [BSD 3-Clause](https://github.com/protocolbuffers/protobuf/blob/v31.1/LICENSE)，[对应源码](https://github.com/protocolbuffers/protobuf/tree/v31.1) |

[licenses/](licenses/) 保存组件许可文本，在整合 JAR 中也可从 `META-INF/sms/licenses/` 读取。Release 的 `third-party-sources-v1.0.0.zip` 提供与整合包同版本的第三方源码，包括 JDBC 驱动与图表库的上游源码树。项目源码随同一版本标签提供。可以从该标签检出源码，调整 `pom.xml` 中的依赖并重新执行 `mvn package`，以重新链接修改后的库。
