-- ====================================================
-- V18: 三岗题库内容扩充（每岗 +9 题，含 2 道跨岗场景题）
--
-- 来源：公开面经高频题整理（牛客 2025 Java 面试图谱/高频 200 题、
--       CSDN/掘金 2025 Vue3 高频题、面试鸭 AI 应用题库等）。
-- 覆盖四类：TECH_BASIC / PROJECT / SCENARIO / BEHAVIOR。
-- 其中 2 道场景题跨岗位，用于演示"同题多岗位差异化评分"。
-- 幂等：题目按 question 内容判重，岗位关联用 ON DUPLICATE KEY UPDATE。
-- ====================================================
USE interview_ai;

-- ============ Java 后端（9 题） ============

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '线程池的核心参数有哪些？任务提交后的执行顺序和拒绝策略是怎样的？', 'TECH_BASIC', '线程池', 'MEDIUM',
       'PUBLIC_MATERIAL', '牛客 2025 Java 面试图谱', '核心参数含 corePoolSize、maximumPoolSize、keepAliveTime、workQueue、threadFactory、handler；执行顺序为核心线程→队列→非核心线程→拒绝策略；四种拒绝策略及其业务影响。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '线程池的核心参数有哪些？任务提交后的执行顺序和拒绝策略是怎样的？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 1, '追问：IO 密集与 CPU 密集的参数为什么不一样？队列满了线程数还会涨吗？',
       '["能否说出七个核心参数", "执行顺序（核心→队列→最大→拒绝）是否正确", "拒绝策略与业务影响", "参数如何按任务类型估算"]'
FROM `question_bank` WHERE `question` = '线程池的核心参数有哪些？任务提交后的执行顺序和拒绝策略是怎样的？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT 'MySQL 为什么选 B+ 树而不是 B 树或哈希表？哪些写法会导致索引失效？', 'TECH_BASIC', 'MySQL 索引', 'MEDIUM',
       'PUBLIC_MATERIAL', '牛客 2025 Java 面试图谱', 'B+ 树矮胖、叶子节点成链表利于范围查询；哈希不支持范围与排序；失效场景含最左前缀不满足、隐式类型转换、函数操作、前导模糊匹配、OR 混合非索引列等。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = 'MySQL 为什么选 B+ 树而不是 B 树或哈希表？哪些写法会导致索引失效？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 1, '追问：联合索引的最左前缀在你们项目里是怎么用的？',
       '["B+ 树特性与范围查询优势", "哈希与 B 树的对比是否准确", "索引失效场景是否具体", "能否举出自己项目中的例子"]'
FROM `question_bank` WHERE `question` = 'MySQL 为什么选 B+ 树而不是 B 树或哈希表？哪些写法会导致索引失效？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '缓存穿透、击穿、雪崩分别是什么？你会分别怎么防？', 'TECH_BASIC', 'Redis 缓存', 'MEDIUM',
       'PUBLIC_MATERIAL', '牛客 2025 Java 高频 200 题', '穿透：查询不存在数据，用布隆过滤器或缓存空值；击穿：热点 key 过期瞬间大量回源，用互斥重建或逻辑过期；雪崩：大量 key 同时失效，用过期时间打散与多级缓存。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '缓存穿透、击穿、雪崩分别是什么？你会分别怎么防？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '追问：互斥重建拿不到锁的请求该怎么处理？',
       '["三个概念区分是否准确", "对策与问题一一对应", "有无提到兜底与监控", "是否结合自己项目的缓存结构"]'
FROM `question_bank` WHERE `question` = '缓存穿透、击穿、雪崩分别是什么？你会分别怎么防？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '说说 Spring Bean 的生命周期，以及为什么解决循环依赖需要三级缓存？', 'TECH_BASIC', 'Spring IoC', 'HARD',
       'PUBLIC_MATERIAL', '牛客 2025 Java 高频 200 题', '生命周期含实例化、属性填充、Aware 回调、初始化前后处理器、初始化、销毁；三级缓存中第三级存工厂，保证 AOP 代理在循环依赖场景下也能提前暴露一致的引用；构造器注入的循环依赖无解。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '说说 Spring Bean 的生命周期，以及为什么解决循环依赖需要三级缓存？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '追问：Spring Boot 2.6 默认禁止循环依赖，你项目里遇到会怎么改？',
       '["生命周期关键节点完整", "AOP 代理与三级缓存的关系", "构造器注入为何无解", "是否看过源码或画过流程"]'
FROM `question_bank` WHERE `question` = '说说 Spring Bean 的生命周期，以及为什么解决循环依赖需要三级缓存？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT 'MySQL 的事务隔离级别有哪些？默认级别下 MVCC 是怎么工作的？', 'TECH_BASIC', 'MySQL 事务', 'MEDIUM',
       'PUBLIC_MATERIAL', '牛客 2025 Java 面试图谱', '读未提交/读已提交/可重复读/串行化；MySQL 默认可重复读；MVCC 依赖 undo log 版本链与 ReadView，RR 在首次快照读时生成 ReadView 并复用，RC 每次快照读重新生成。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = 'MySQL 的事务隔离级别有哪些？默认级别下 MVCC 是怎么工作的？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '追问：RR 下普通 select 和 select for update 的幻读表现为什么不同？',
       '["四个隔离级别与对应问题", "默认 REPEATABLE READ", "ReadView 与版本链是否讲清", "当前读与快照读的幻读差异"]'
FROM `question_bank` WHERE `question` = 'MySQL 的事务隔离级别有哪些？默认级别下 MVCC 是怎么工作的？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '你项目里并发量最高的模块是哪个？怎么保证并发下的数据正确性？', 'PROJECT', '并发一致性', 'MEDIUM',
       'PUBLIC_MATERIAL', '面经项目深挖整理', '考察点：场景与量级具体、冲突点识别（库存/计数/重复提交）、手段与代价（数据库原子扣减、幂等、乐观并发）、验证方式。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '你项目里并发量最高的模块是哪个？怎么保证并发下的数据正确性？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 1, '追问：如果并发再涨十倍，你现在的方案哪里先崩？',
       '["场景与量级是否具体", "冲突点识别准确", "手段与代价讲清", "验证方式可执行"]'
FROM `question_bank` WHERE `question` = '你项目里并发量最高的模块是哪个？怎么保证并发下的数据正确性？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '线上服务频繁 Full GC，接口大量超时，你会怎么排查和止血？', 'SCENARIO', 'JVM 排查', 'HARD',
       'PUBLIC_MATERIAL', '牛客面经（途虎/字节）常见情境整理', '先判断是否需要紧急止血（重启/扩容/限流），再用 GC 日志、jstat、jmap、arthas 定位：区分内存泄漏、大对象、元空间与配置不足，最后验证修复效果。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '线上服务频繁 Full GC，接口大量超时，你会怎么排查和止血？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 1, '追问：dump 文件很大时你怎么分析？',
       '["先止血还是先定位的判断", "工具链（GC 日志/jstat/jmap/arthas）", "泄漏 vs 大对象 vs 配置不足的区分", "排查后如何验证"]'
FROM `question_bank` WHERE `question` = '线上服务频繁 Full GC，接口大量超时，你会怎么排查和止血？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 3, '追问：AI 应用里模型调用耗时与 JVM 堆压力同时升高，你怎么区分归因？',
       '["先止血还是先定位的判断", "能否区分模型推理慢与 JVM 基础设施慢", "工具链是否具体", "排查后如何验证"]'
FROM `question_bank` WHERE `question` = '线上服务频繁 Full GC，接口大量超时，你会怎么排查和止血？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '秒杀场景库存扣减怎么防超卖？说说你的方案和取舍。', 'SCENARIO', '高并发库存', 'HARD',
       'PUBLIC_MATERIAL', '牛客面经（字节/网易）常见情境整理', '可选路径：数据库原子扣减（WHERE stock > 0）、Redis 预扣 + 异步落库、队列串行化；需覆盖唯一约束防重复下单、限流预热、失败回补与对账。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '秒杀场景库存扣减怎么防超卖？说说你的方案和取舍。');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '追问：Redis 预扣后用户不支付，库存怎么回补？',
       '["扣减路径清晰且有取舍", "唯一约束或版本控制", "预热与限流是否提及", "异常回补与对账"]'
FROM `question_bank` WHERE `question` = '秒杀场景库存扣减怎么防超卖？说说你的方案和取舍。'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '讲一次你排查线上问题印象最深的经历，当时怎么定位的？', 'BEHAVIOR', '问题复盘', 'EASY',
       'PUBLIC_MATERIAL', '面经行为面试整理', '考察情境具体（现象/时间/影响面）、行动有顺序与证据、结果与修复、是否有沉淀（监控/规范）。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '讲一次你排查线上问题印象最深的经历，当时怎么定位的？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 3, '追问：如果当时没有日志，你会怎么办？',
       '["情境具体", "行动有顺序与证据", "结果与修复", "有无沉淀"]'
FROM `question_bank` WHERE `question` = '讲一次你排查线上问题印象最深的经历，当时怎么定位的？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

-- ============ Web 前端（9 题） ============

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT 'Vue3 用 Proxy 替代 defineProperty，具体解决了哪些问题？', 'TECH_BASIC', 'Vue3 响应式', 'MEDIUM',
       'PUBLIC_MATERIAL', 'CSDN/掘金 2025 Vue3 高频题整理', 'Proxy 可拦截新增/删除属性与数组索引、支持 Map/Set、嵌套对象懒代理；defineProperty 需递归遍历初始化且无法监听属性增删；兼容性是 Proxy 的代价。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = 'Vue3 用 Proxy 替代 defineProperty，具体解决了哪些问题？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 1, '追问：ref 和 reactive 什么时候用哪个？解构为什么会丢响应式？',
       '["增删属性与数组监听", "嵌套懒代理", "Map/Set 支持", "性能与兼容性取舍"]'
FROM `question_bank` WHERE `question` = 'Vue3 用 Proxy 替代 defineProperty，具体解决了哪些问题？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT 'setTimeout 和 Promise 的回调执行顺序有什么不同？为什么？', 'TECH_BASIC', '事件循环', 'MEDIUM',
       'PUBLIC_MATERIAL', '百度智能云 2025 前端八股整理', '同步代码 → 微任务（Promise.then、queueMicrotask）→ 宏任务（setTimeout）；微任务队列在每轮宏任务结束后清空；async/await 中 await 之后的部分相当于 then 回调。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = 'setTimeout 和 Promise 的回调执行顺序有什么不同？为什么？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 1, '追问：Vue 的 nextTick 为什么基于微任务？',
       '["同步→微任务→宏任务顺序正确", "微任务队列清空机制", "async/await 等价 Promise 链", "能否指出真实场景"]'
FROM `question_bank` WHERE `question` = 'setTimeout 和 Promise 的回调执行顺序有什么不同？为什么？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '什么操作会触发重排和重绘？怎么减少它们？', 'TECH_BASIC', '浏览器渲染', 'MEDIUM',
       'PUBLIC_MATERIAL', '百度智能云 2025 前端八股整理', '渲染管线：DOM/CSSOM → 渲染树 → 布局（重排）→ 绘制（重绘）→ 合成；改几何属性触发重排代价高；transform 只触发合成；批量读写与 requestAnimationFrame 可减少抖动。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '什么操作会触发重排和重绘？怎么减少它们？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '追问：为什么 transform 动画比 top/left 流畅？',
       '["渲染管线顺序正确", "重排代价大于重绘", "transform 与合成层", "批量读写与 rAF"]'
FROM `question_bank` WHERE `question` = '什么操作会触发重排和重绘？怎么减少它们？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT 'v-for 里为什么不能用 index 当 key？', 'TECH_BASIC', '虚拟 DOM', 'MEDIUM',
       'PUBLIC_MATERIAL', '2025 前端面试高频考点整理', 'diff 按 type 与 key 复用节点；头部插入时 index 作 key 使后续节点 key 全变，无法复用只能全量重建，输入类组件还会状态错乱；应使用业务唯一 id。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = 'v-for 里为什么不能用 index 当 key？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '追问：没有稳定 id 的列表你怎么处理？',
       '["diff 复用逻辑与 key 的关系", "头部插入全量重建的例子", "输入类组件状态错乱风险", "正确做法"]'
FROM `question_bank` WHERE `question` = 'v-for 里为什么不能用 index 当 key？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '强缓存和协商缓存的区别是什么？你们项目是怎么配的？', 'TECH_BASIC', 'HTTP 缓存', 'MEDIUM',
       'PUBLIC_MATERIAL', '百度智能云 2025 前端八股整理', '强缓存 Cache-Control/Expires 不发请求；协商缓存 Last-Modified/ETag 回源校验 304；优先级 Cache-Control > Expires、ETag > Last-Modified；常见策略是带哈希指纹的静态资源长缓存、index.html 不缓存。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '强缓存和协商缓存的区别是什么？你们项目是怎么配的？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '追问：发版后用户拿到旧 index.html 怎么排查？',
       '["两类缓存机制与字段", "优先级与命中流程", "哈希指纹与 html 不缓存策略", "刷新与强刷差异"]'
FROM `question_bank` WHERE `question` = '强缓存和协商缓存的区别是什么？你们项目是怎么配的？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '你做过的最复杂的前端交互是什么？难点和解决过程说一说。', 'PROJECT', '交互实现', 'MEDIUM',
       'PUBLIC_MATERIAL', '面经项目深挖整理', '考察需求与约束具体、状态与边界处理、性能或兼容考虑、结果可验证。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '你做过的最复杂的前端交互是什么？难点和解决过程说一说。');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 1, '追问：如果要求兼容到低版本浏览器，你的方案要改哪里？',
       '["需求与约束具体", "状态与边界处理", "性能或兼容考虑", "结果可验证"]'
FROM `question_bank` WHERE `question` = '你做过的最复杂的前端交互是什么？难点和解决过程说一说。'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '一万条数据的列表直接渲染就卡死，你怎么优化到流畅滚动？', 'SCENARIO', '渲染性能', 'MEDIUM',
       'PUBLIC_MATERIAL', '2025 前端面试高频考点整理', '核心是虚拟滚动：只渲染可视区及缓冲区，滚动时按偏移重算窗口；配合 key 复用、节流；备选分页与搜索降载。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '一万条数据的列表直接渲染就卡死，你怎么优化到流畅滚动？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 1, '追问：不定高行高的虚拟列表怎么处理？',
       '["虚拟滚动核心（只渲染可视区）", "key 与组件复用", "滚动重算与节流", "备选方案"]'
FROM `question_bank` WHERE `question` = '一万条数据的列表直接渲染就卡死，你怎么优化到流畅滚动？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 3, '追问：流式输出的对话记录越来越长，前端怎么避免越聊越卡？',
       '["虚拟滚动概念是否了解", "流式长内容渲染的适配", "性能监控指标", "备选方案"]'
FROM `question_bank` WHERE `question` = '一万条数据的列表直接渲染就卡死，你怎么优化到流畅滚动？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '发版后首屏变慢，打包产物体积翻倍，你会怎么定位和优化？', 'SCENARIO', '构建优化', 'MEDIUM',
       'PUBLIC_MATERIAL', '2025 前端面试高频考点整理', '先量化：bundle 分析与资源瀑布；定位大依赖与重复打包；路由懒加载、按需引入、压缩与分包；长期设体积预算防劣化。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '发版后首屏变慢，打包产物体积翻倍，你会怎么定位和优化？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '追问：两个页面引了同一个库的不同版本，你怎么处理？',
       '["先量化再动手", "定位大依赖", "懒加载与按需引入", "长期防劣化"]'
FROM `question_bank` WHERE `question` = '发版后首屏变慢，打包产物体积翻倍，你会怎么定位和优化？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '和后端联调时出过什么分歧？后来怎么定的？', 'BEHAVIOR', '协作联调', 'EASY',
       'PUBLIC_MATERIAL', '面经行为面试整理', '考察分歧具体（接口设计/异常约定/时序）、沟通不指责、以约定或文档收尾、后续避免复发。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '和后端联调时出过什么分歧？后来怎么定的？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 3, '追问：如果后端坚持不改，你前端怎么兜底？',
       '["分歧具体", "沟通方式不指责", "以约定或文档收尾", "是否避免复发"]'
FROM `question_bank` WHERE `question` = '和后端联调时出过什么分歧？后来怎么定的？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

-- ============ AI 应用开发（9 题） ============

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '知识频繁更新、还要求回答可溯源，你会选 RAG 还是微调？为什么？', 'TECH_BASIC', 'RAG vs 微调', 'MEDIUM',
       'PUBLIC_MATERIAL', '面试鸭 AI 应用题库 / CSDN 大模型应用高频题', 'RAG：知识外置、更新即生效、可溯源、成本可控；微调：改变模型行为与风格、更新需重训；两者可组合。判断维度为更新频率、溯源要求、成本与数据量。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '知识频繁更新、还要求回答可溯源，你会选 RAG 还是微调？为什么？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 1, '追问：什么情况下两个都要上？',
       '["两种路线的本质区别", "更新频率/溯源/成本三维判断", "知道可组合使用", "结合自身项目说明"]'
FROM `question_bank` WHERE `question` = '知识频繁更新、还要求回答可溯源，你会选 RAG 还是微调？为什么？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT 'Function Calling 的完整流程是什么？模型怎么学会调用工具？', 'TECH_BASIC', '工具调用', 'MEDIUM',
       'PUBLIC_MATERIAL', '面试鸭 AI 应用题库', '流程：应用定义工具 schema → 模型输出调用意图与参数 → 应用执行工具 → 结果回填再生成；模型不执行工具只产生意图；需考虑参数校验、失败处理与并行调用。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = 'Function Calling 的完整流程是什么？模型怎么学会调用工具？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 1, '追问：工具返回错误时，你会直接把报错塞回模型吗？',
       '["工具 schema 定义", "意图→执行→回填闭环", "参数校验与失败处理", "并行调用与超时"]'
FROM `question_bank` WHERE `question` = 'Function Calling 的完整流程是什么？模型怎么学会调用工具？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT 'Embedding 是怎么把语义变成可检索的？HNSW 这类索引做了什么取舍？', 'TECH_BASIC', '向量检索', 'MEDIUM',
       'PUBLIC_MATERIAL', '面试鸭 AI 应用题库 / CSDN 大模型应用高频题', '文本编码为高维向量，语义相近则向量距离近；精确最近邻代价高，HNSW 用分层图近似检索，牺牲少量召回率换速度；维度与模型选型影响效果。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = 'Embedding 是怎么把语义变成可检索的？HNSW 这类索引做了什么取舍？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '追问：为什么有了向量还要保留 BM25？',
       '["向量空间相似度=语义相似", "精确检索代价与 ANN 取舍", "召回率与速度权衡", "维度与模型选型影响"]'
FROM `question_bank` WHERE `question` = 'Embedding 是怎么把语义变成可检索的？HNSW 这类索引做了什么取舍？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT 'temperature、top_p 这些参数分别控制什么？不同业务怎么选？', 'TECH_BASIC', '生成参数', 'MEDIUM',
       'PUBLIC_MATERIAL', 'CSDN 大模型应用高频题', 'temperature 控制分布平坦度，越低越确定；top_p/top_k 按累计概率或数量截断候选；抽取/分类类任务用低温，创作类可提高；重复惩罚缓解复读。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = 'temperature、top_p 这些参数分别控制什么？不同业务怎么选？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '追问：结构化抽取任务你会把参数设成多少？为什么？',
       '["temperature 的作用讲清", "top_p/top_k 截断", "任务类型对应取值", "重复惩罚的作用"]'
FROM `question_bank` WHERE `question` = 'temperature、top_p 这些参数分别控制什么？不同业务怎么选？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '怎么让模型稳定输出 JSON？几种方式各有什么区别？', 'TECH_BASIC', '结构化输出', 'MEDIUM',
       'PUBLIC_MATERIAL', 'CSDN 大模型应用高频题', 'JSON Mode/约束解码在解码层强制合法；Function Calling 借助工具 schema；prompt 约束最脆弱；都应配 schema 校验、失败重试与降级。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '怎么让模型稳定输出 JSON？几种方式各有什么区别？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '追问：模型偶尔输出带注释的 JSON，你的解析层怎么兜底？',
       '["三种方式区别清楚", "prompt 约束的脆弱性", "解析失败的重试与降级", "schema 校验"]'
FROM `question_bank` WHERE `question` = '怎么让模型稳定输出 JSON？几种方式各有什么区别？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '你项目里的文档分块策略是怎么定的？为什么这么切？', 'PROJECT', '文档分块', 'MEDIUM',
       'PUBLIC_MATERIAL', '大模型应用项目深挖整理', '分块太大稀释语义、太小丢上下文；按章节/标题结构切优于纯固定长度；块间重叠与标题携带缓解边界断裂；最终应以评测集验证而非拍脑袋。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '你项目里的文档分块策略是怎么定的？为什么这么切？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 1, '追问：表格和代码块你怎么切？',
       '["分块大小与召回率的关系", "结构切 vs 固定长度 vs 语义切", "重叠与标题携带", "用评测验证而非拍脑袋"]'
FROM `question_bank` WHERE `question` = '你项目里的文档分块策略是怎么定的？为什么这么切？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT 'RAG 回答引用了根本不存在的原文，用户发现是编的，你怎么排查和治理？', 'SCENARIO', '幻觉治理', 'HARD',
       'PUBLIC_MATERIAL', 'CSDN 大模型应用高频题 bad case 整理', '先区分检索失败与生成越界：核对召回片段是否含答案；引用做可回溯校验（答案是否出自给定片段）；prompt 约束仅依据资料作答并允许回答不知道；建评测集回归。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = 'RAG 回答引用了根本不存在的原文，用户发现是编的，你怎么排查和治理？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '追问：资料里没有答案的问题，系统该怎么回答？',
       '["检索失败与生成越界的区分", "引用可回溯校验", "prompt 约束与拒答边界", "评测集回归"]'
FROM `question_bank` WHERE `question` = 'RAG 回答引用了根本不存在的原文，用户发现是编的，你怎么排查和治理？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '多轮对话越聊越长，token 成本线性上涨，记忆系统你会怎么设计？', 'SCENARIO', '记忆管理', 'HARD',
       'PUBLIC_MATERIAL', '大模型应用项目深挖整理', '分层：最近几轮保留原文、近期对话用 LLM 摘要、长期知识入向量库按需检索；摘要有时效与失真风险，关键约束要单独保留；成本与效果按业务权衡。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '多轮对话越聊越长，token 成本线性上涨，记忆系统你会怎么设计？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '追问：摘要把关键约束丢掉了怎么办？',
       '["分层结构完整", "摘要的时效与失真控制", "成本与效果权衡", "与业务场景结合"]'
FROM `question_bank` WHERE `question` = '多轮对话越聊越长，token 成本线性上涨，记忆系统你会怎么设计？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '讲一次你迭代 prompt 明显改善效果的经历，怎么确认是 prompt 起作用？', 'BEHAVIOR', 'Prompt 迭代', 'EASY',
       'PUBLIC_MATERIAL', '面经行为面试整理', '考察改动前后的对照、变量控制（只改一处）、评测样本量化、失败版本的反思。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '讲一次你迭代 prompt 明显改善效果的经历，怎么确认是 prompt 起作用？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 3, '追问：换了个模型版本，prompt 要重调吗？',
       '["改动前后有对照", "变量控制", "评测样本量化", "失败版本的反思"]'
FROM `question_bank` WHERE `question` = '讲一次你迭代 prompt 明显改善效果的经历，怎么确认是 prompt 起作用？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);
