# CLAUDE.md — AI 面试模拟系统项目规则

## 项目定位
AI 智能面试模拟系统，为求职者提供基于 JD+简历的个性化模拟面试与面经知识库服务。

## 技术栈
- 后端：SpringBoot 2.7.x + MyBatis-Plus 3.5.x + MySQL 8.0 + Redis 7.x + JWT + Knife4j
- AI：DeepSeek API (OpenAI 兼容格式)
- PDF 解析：Apache PDFBox 2.x
- 工具库：Hutool 5.8.x
- 前端：Vue3 + Element Plus + Axios

## 分层规范

### Controller 层（控制层）
- 只做三件事：接收参数、调用 Service、返回结果
- 不写任何业务逻辑
- 使用 `@Validated` 校验入参
- 返回统一格式 `Result<T>`

### Service 层（服务层）
- 所有业务逻辑写在这里
- 一个 Service 只做一件核心事情
- 调用 Mapper 获取数据，不直接操作数据库
- 异常情况抛 `BusinessException`，不要返回 null

### Mapper 层（数据访问层）
- 继承 MyBatis-Plus `BaseMapper<T>`
- 只写数据库操作，不写业务逻辑
- 复杂查询写在 XML 或使用 LambdaQueryWrapper

## 命名规范
- 类名：大驼峰 `InterviewRecord`
- 方法名/变量名：小驼峰 `startInterview`
- 常量：全大写蛇形 `MAX_QUESTION_COUNT`
- 包名：全小写
- Entity 与表名一致（下划线转驼峰自动处理）
- 入参 DTO：`XxxRequest` 结尾
- 出参 DTO：`XxxResponse` 结尾
- 视图对象：`XxxVO` 结尾
- 不使用拼音，不用缩写（DTO/VO/ID/AI 等通用缩写除外）

## 统一响应格式
```java
Result<T> {
    code: Integer,    // 200成功，其他为错误码
    message: String,  // 提示信息
    data: T           // 响应数据
}
```
- 成功用 `Result.success(data)`
- 失败用 `Result.fail(code, message)`

## 异常处理
- 业务异常统一抛 `BusinessException(code, message)`
- 由 `GlobalExceptionHandler` 统一捕获并包装为 `Result`
- Controller 层禁止写 try-catch
- 参数校验失败由 Spring Validation 自动抛出，GlobalExceptionHandler 统一处理

## 参数校验
- 使用 `@NotNull` `@NotBlank` `@Size` 等 JSR-303 注解
- 不在 Service 层手写 `if (xxx == null)` 判断
- 嵌套对象使用 `@Valid`

## 敏感信息
- API Key、数据库密码等放 `application-dev.yml`
- `application-dev.yml` 已在 `.gitignore` 中，不提交
- 代码中通过 `@Value` 注入，不硬编码

## Git 提交规范（Conventional Commits）
- `feat: 功能描述`
- `fix: 修复描述`
- `docs: 文档更新`
- `refactor: 重构描述`
- `style: 代码格式调整`
- `chore: 构建/配置变更`

## 禁止事项
- ❌ 不硬编码中文错误消息（统一用 ResultCode 枚举）
- ❌ Entity 不暴露到 Controller 层（用 VO/DTO 转换）
- ❌ 不在循环中操作数据库（用批量操作）
- ❌ 不用 `System.out.println` 打日志（用 Slf4j）
- ❌ 不提交 `.idea/` `target/` `*.log` 到 Git
