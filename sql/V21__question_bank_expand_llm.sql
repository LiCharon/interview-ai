-- V21: 大模型批量生成的仿真题库（补充 V20）
-- 由脚本调 DeepSeek 按高频考点改写，题面为面试官口吻；幂等：按 question 判重。
USE interview_ai;

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '线上订单服务用的线程池核心数 8、最大数 8、队列长度 200，大促时大量请求被拒。你会怎么调整参数和拒绝策略，并说明取舍？', 'SCENARIO', '线程池参数与拒绝策略', 'HARD',
       'PUBLIC_MATERIAL', 'JavaGuide 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '线上订单服务用的线程池核心数 8、最大数 8、队列长度 200，大促时大量请求被拒。你会怎么调整参数和拒绝策略，并说明取舍？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '如果请求必须不丢，拒绝策略改成 CallerRuns 会带来什么连锁影响？', '["分析任务类型（CPU/IO 密集）决定核心与最大线程数", "队列长度与最大线程数的配合关系及有界队列意义", "拒绝策略选择及降级、补偿、监控告警方案"]'
FROM `question_bank` WHERE `question` = '线上订单服务用的线程池核心数 8、最大数 8、队列长度 200，大促时大量请求被拒。你会怎么调整参数和拒绝策略，并说明取舍？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '有同事在方法里 new 了一个 1MB 的数组并返回，调用方很快丢弃。这个对象在 JVM 里到底分在哪，什么情况下会直接进老年代？', 'TECH_BASIC', 'JVM 内存区域与对象分配', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '有同事在方法里 new 了一个 1MB 的数组并返回，调用方很快丢弃。这个对象在 JVM 里到底分在哪，什么情况下会直接进老年代？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '如果栈上分配和 TLAB 都失效，分配失败时 JVM 会走哪些路径？', '["对象优先在 Eden 分配", "大对象直接进老年代及阈值参数", "TLAB 与逃逸分析栈上分配的条件"]'
FROM `question_bank` WHERE `question` = '有同事在方法里 new 了一个 1MB 的数组并返回，调用方很快丢弃。这个对象在 JVM 里到底分在哪，什么情况下会直接进老年代？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '你们服务堆 8G、延迟敏感，现在用 Parallel GC 偶尔停顿 1 秒以上。你会怎么选收集器并给出关键 JVM 参数？', 'SCENARIO', 'GC 算法与收集器选择', 'HARD',
       'PUBLIC_MATERIAL', 'JavaGuide 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '你们服务堆 8G、延迟敏感，现在用 Parallel GC 偶尔停顿 1 秒以上。你会怎么选收集器并给出关键 JVM 参数？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '换成 G1 后怎么定 MaxGCPauseMillis 和 Region 大小？依据是什么？', '["根据延迟与吞吐目标选择 G1/ZGC 等收集器", "说明分代、标记复制、并发标记等算法差异", "给出堆、停顿目标、Region 等关键参数及验证方式"]'
FROM `question_bank` WHERE `question` = '你们服务堆 8G、延迟敏感，现在用 Parallel GC 偶尔停顿 1 秒以上。你会怎么选收集器并给出关键 JVM 参数？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '项目里要做一个插件式支付渠道，各渠道实现类放在独立 jar 中。你如何设计类加载器并保证核心接口不被覆盖？', 'PROJECT', '类加载与双亲委派', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '项目里要做一个插件式支付渠道，各渠道实现类放在独立 jar 中。你如何设计类加载器并保证核心接口不被覆盖？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '如果插件里也带了同名核心接口类，双亲委派下会加载哪个？怎么防止冲突？', '["自定义 ClassLoader 隔离插件依赖", "双亲委派模型与父加载器优先", "打破双亲委派的场景及接口白名单、SPI 设计"]'
FROM `question_bank` WHERE `question` = '项目里要做一个插件式支付渠道，各渠道实现类放在独立 jar 中。你如何设计类加载器并保证核心接口不被覆盖？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '接口里用 ThreadLocal 存用户上下文，压测时发现线程复用后旧用户信息串了，还疑似内存泄漏。你怎么排查和修复？', 'SCENARIO', 'ThreadLocal 原理与内存泄漏', 'HARD',
       'PUBLIC_MATERIAL', 'JavaGuide 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '接口里用 ThreadLocal 存用户上下文，压测时发现线程复用后旧用户信息串了，还疑似内存泄漏。你怎么排查和修复？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '为什么 key 是弱引用还会泄漏？remove 应该放在哪一层最稳妥？', '["ThreadLocalMap 以 ThreadLocal 为弱引用 key、value 强引用", "线程池复用导致未清理的脏数据", "finally 中 remove 及包装拦截器统一清理"]'
FROM `question_bank` WHERE `question` = '接口里用 ThreadLocal 存用户上下文，压测时发现线程复用后旧用户信息串了，还疑似内存泄漏。你怎么排查和修复？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '秒杀扣库存用 CAS 更新，压测时出现库存被多扣。你怀疑 ABA，怎么复现、定位并给出修复方案？', 'TECH_BASIC', 'CAS 与 ABA 问题', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '秒杀扣库存用 CAS 更新，压测时出现库存被多扣。你怀疑 ABA，怎么复现、定位并给出修复方案？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, 'AtomicStampedReference 能解决，但高并发下性能怎么权衡？还有别的方案吗？', '["CAS 比较并交换原理与自旋开销", "ABA 产生条件及版本号/时间戳解决", "结合业务用锁、数据库乐观锁版本字段或原子类选择"]'
FROM `question_bank` WHERE `question` = '秒杀扣库存用 CAS 更新，压测时出现库存被多扣。你怀疑 ABA，怎么复现、定位并给出修复方案？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '线上服务偶发线程阻塞，你怀疑是自定义可重入锁实现有问题。说说你如何用 AQS 设计这个锁，state 和等待队列分别怎么管理？', 'TECH_BASIC', 'AQS 与锁实现', 'HARD',
       'PUBLIC_MATERIAL', 'JavaGuide 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '线上服务偶发线程阻塞，你怀疑是自定义可重入锁实现有问题。说说你如何用 AQS 设计这个锁，state 和等待队列分别怎么管理？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '如果这个锁需要支持超时获取，AQS 里应该怎么改？', '["state 表示重入次数，CAS 修改", "独占模式下 acquire/release 与队列节点唤醒", "tryAcquire/tryRelease 模板方法扩展点", "Condition 与等待队列的关系"]'
FROM `question_bank` WHERE `question` = '线上服务偶发线程阻塞，你怀疑是自定义可重入锁实现有问题。说说你如何用 AQS 设计这个锁，state 和等待队列分别怎么管理？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '你们缓存更新逻辑用 ConcurrentHashMap 存热点数据，高并发下既有读又有 put，你怎么保证计数和写入不串？说说具体用的方法。', 'SCENARIO', 'ConcurrentHashMap 并发机制', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '你们缓存更新逻辑用 ConcurrentHashMap 存热点数据，高并发下既有读又有 put，你怎么保证计数和写入不串？说说具体用的方法。');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, 'computeIfAbsent 里如果做耗时操作会有什么问题？', '["CAS + synchronized 分段锁桶头节点", "size 用 CounterCell 分散计数", "复合操作用 compute/merge 保证原子性", "避免在映射函数中做阻塞操作"]'
FROM `question_bank` WHERE `question` = '你们缓存更新逻辑用 ConcurrentHashMap 存热点数据，高并发下既有读又有 put，你怎么保证计数和写入不串？说说具体用的方法。'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '生产环境线程 dump 发现两个线程互相持有对方需要的锁，服务卡住。你现场怎么定位、怎么恢复，事后怎么从代码上预防？', 'SCENARIO', '死锁检测与预防', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '生产环境线程 dump 发现两个线程互相持有对方需要的锁，服务卡住。你现场怎么定位、怎么恢复，事后怎么从代码上预防？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '如果锁顺序无法统一，还有什么手段避免死锁？', '["jstack 识别 deadlock 及持有等待链", "恢复手段：重启或 kill 线程", "统一加锁顺序、tryLock 超时", "减少锁粒度和持锁时间"]'
FROM `question_bank` WHERE `question` = '生产环境线程 dump 发现两个线程互相持有对方需要的锁，服务卡住。你现场怎么定位、怎么恢复，事后怎么从代码上预防？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '同一个订单查询，在可重复读隔离级别下两次读到状态不一致，你怀疑和 MVCC 有关。能解释下 RR 下快照读和当前读的差异吗？', 'TECH_BASIC', 'MySQL 事务隔离级别与 MVCC', 'HARD',
       'PUBLIC_MATERIAL', 'JavaGuide 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '同一个订单查询，在可重复读隔离级别下两次读到状态不一致，你怀疑和 MVCC 有关。能解释下 RR 下快照读和当前读的差异吗？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, 'RR 下幻读在什么情况下还会出现？', '["ReadView 与 undo log 版本链", "快照读用一致性视图，当前读读最新", "RR 下快照在首次读时创建", "间隙锁与幻读的关系"]'
FROM `question_bank` WHERE `question` = '同一个订单查询，在可重复读隔离级别下两次读到状态不一致，你怀疑和 MVCC 有关。能解释下 RR 下快照读和当前读的差异吗？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '有个按手机号查用户的接口，SQL 里字段做了函数处理，结果没走索引。你排查索引失效时会重点看哪些写法？', 'TECH_BASIC', '索引失效场景', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '有个按手机号查用户的接口，SQL 里字段做了函数处理，结果没走索引。你排查索引失效时会重点看哪些写法？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '联合索引下范围查询后面的列还能用上索引吗？', '["字段上使用函数或隐式类型转换", "前导模糊、or 条件、不等号", "联合索引最左前缀原则", "explain 看 type 和 key"]'
FROM `question_bank` WHERE `question` = '有个按手机号查用户的接口，SQL 里字段做了函数处理，结果没走索引。你排查索引失效时会重点看哪些写法？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '后台订单列表用 limit 100000,20 翻页越来越慢，产品又不让去掉跳页。你准备怎么优化这个深分页查询？', 'SCENARIO', '深分页优化', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '后台订单列表用 limit 100000,20 翻页越来越慢，产品又不让去掉跳页。你准备怎么优化这个深分页查询？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '如果排序字段不唯一，延迟关联还能用吗？', '["延迟关联先取主键再回表", "基于上次最大 id 的游标分页", "覆盖索引减少回表", "业务上限制最大页数"]'
FROM `question_bank` WHERE `question` = '后台订单列表用 limit 100000,20 翻页越来越慢，产品又不让去掉跳页。你准备怎么优化这个深分页查询？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '线上订单库主从延迟突然升到3秒，用户下单后立刻查订单却查不到，投诉很多。说说你会怎么定位和临时止血？', 'SCENARIO', '读写分离与主从延迟', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '线上订单库主从延迟突然升到3秒，用户下单后立刻查订单却查不到，投诉很多。说说你会怎么定位和临时止血？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '如果强制走主库后主库压力翻倍，你接下来怎么设计分流？', '["定位主从延迟原因", "临时止血方案如关键读走主库", "后续分流与监控设计"]'
FROM `question_bank` WHERE `question` = '线上订单库主从延迟突然升到3秒，用户下单后立刻查订单却查不到，投诉很多。说说你会怎么定位和临时止血？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '订单表按用户ID分了16库，现在运营要按商家维度查近30天订单，SQL 没法直接路由。你会怎么设计查询方案？', 'SCENARIO', '分库分表与多维度查询', 'HARD',
       'PUBLIC_MATERIAL', 'JavaGuide 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '订单表按用户ID分了16库，现在运营要按商家维度查近30天订单，SQL 没法直接路由。你会怎么设计查询方案？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '异构索引表同步延迟时，运营看到的数据不一致你怎么兜底？', '["识别分片键与查询维度冲突", "异构索引或宽表方案", "同步延迟与一致性兜底"]'
FROM `question_bank` WHERE `question` = '订单表按用户ID分了16库，现在运营要按商家维度查近30天订单，SQL 没法直接路由。你会怎么设计查询方案？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '商品详情缓存过期瞬间，大量请求同时打到数据库，CPU 直接飙满。你会在代码和缓存层分别怎么防？', 'SCENARIO', '缓存击穿', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '商品详情缓存过期瞬间，大量请求同时打到数据库，CPU 直接飙满。你会在代码和缓存层分别怎么防？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '互斥锁重建缓存时，锁超时和失败重试你怎么处理？', '["识别击穿场景", "互斥锁或逻辑过期方案", "锁超时与降级处理"]'
FROM `question_bank` WHERE `question` = '商品详情缓存过期瞬间，大量请求同时打到数据库，CPU 直接飙满。你会在代码和缓存层分别怎么防？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '你用 Redis 实现订单防重复提交锁，业务执行偶尔超过锁过期时间，导致两个请求同时进入。你会怎么改锁的续期机制？', 'TECH_BASIC', 'Redis 分布式锁与续期', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '你用 Redis 实现订单防重复提交锁，业务执行偶尔超过锁过期时间，导致两个请求同时进入。你会怎么改锁的续期机制？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '续期线程和业务线程生命周期怎么绑定，宕机后锁怎么释放？', '["唯一 value 标识持有者", "看门狗续期机制", "释放锁的原子性与宕机处理"]'
FROM `question_bank` WHERE `question` = '你用 Redis 实现订单防重复提交锁，业务执行偶尔超过锁过期时间，导致两个请求同时进入。你会怎么改锁的续期机制？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '活动期间某个爆款商品 key 的 QPS 比其他 key 高几百倍，单节点 Redis CPU 被打满。你会怎么发现并治理这个热 key？', 'SCENARIO', 'Redis 热 key 与大 key', 'HARD',
       'PUBLIC_MATERIAL', 'JavaGuide 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '活动期间某个爆款商品 key 的 QPS 比其他 key 高几百倍，单节点 Redis CPU 被打满。你会怎么发现并治理这个热 key？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '热 key 本地缓存后，库存扣减的一致性你怎么保证？', '["热 key 发现手段", "本地缓存或 key 拆分", "库存一致性保障"]'
FROM `question_bank` WHERE `question` = '活动期间某个爆款商品 key 的 QPS 比其他 key 高几百倍，单节点 Redis CPU 被打满。你会怎么发现并治理这个热 key？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '支付成功消息要保证不丢且按订单顺序消费，消费者偶尔重复收到消息。你会怎么设计生产、存储和消费链路？', 'PROJECT', '消息队列可靠性与顺序', 'HARD',
       'PUBLIC_MATERIAL', 'JavaGuide 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '支付成功消息要保证不丢且按订单顺序消费，消费者偶尔重复收到消息。你会怎么设计生产、存储和消费链路？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '顺序消费时某个消息一直失败阻塞队列，你怎么处理？', '["生产端确认与持久化", "顺序分区与消费幂等", "失败阻塞与重试策略"]'
FROM `question_bank` WHERE `question` = '支付成功消息要保证不丢且按订单顺序消费，消费者偶尔重复收到消息。你会怎么设计生产、存储和消费链路？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '支付回调接口在高峰期偶尔重复扣款，你会怎么设计幂等方案？请结合唯一键、状态机和分布式锁说明取舍。', 'SCENARIO', '接口幂等设计', 'HARD',
       'PUBLIC_MATERIAL', 'JavaGuide 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '支付回调接口在高峰期偶尔重复扣款，你会怎么设计幂等方案？请结合唯一键、状态机和分布式锁说明取舍。');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '如果唯一键冲突后需要返回原结果，但原记录还在事务未提交，怎么处理？', '["幂等键/业务唯一键设计", "状态机与重复请求识别", "分布式锁粒度与超时", "并发与事务边界"]'
FROM `question_bank` WHERE `question` = '支付回调接口在高峰期偶尔重复扣款，你会怎么设计幂等方案？请结合唯一键、状态机和分布式锁说明取舍。'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '秒杀接口用固定窗口限流时，临界点两秒内被打进双倍流量，你会换成哪种算法？给出关键参数和实现思路。', 'TECH_BASIC', '限流算法', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '秒杀接口用固定窗口限流时，临界点两秒内被打进双倍流量，你会换成哪种算法？给出关键参数和实现思路。');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '令牌桶预热和突发容量怎么配？', '["固定窗口临界问题", "滑动窗口/令牌桶/漏桶对比", "参数与突发流量", "分布式限流实现"]'
FROM `question_bank` WHERE `question` = '秒杀接口用固定窗口限流时，临界点两秒内被打进双倍流量，你会换成哪种算法？给出关键参数和实现思路。'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '下游订单服务超时导致调用方线程池打满，你如何配置熔断和降级？请说明触发条件、恢复策略和兜底返回值。', 'SCENARIO', '服务熔断与降级', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '下游订单服务超时导致调用方线程池打满，你如何配置熔断和降级？请说明触发条件、恢复策略和兜底返回值。');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '半开状态放多少流量？', '["熔断阈值与统计窗口", "半开恢复策略", "降级兜底与业务一致性", "线程池隔离"]'
FROM `question_bank` WHERE `question` = '下游订单服务超时导致调用方线程池打满，你如何配置熔断和降级？请说明触发条件、恢复策略和兜底返回值。'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '项目里有个切面在同类方法调用时没生效，你排查后发现是代理问题。说说 Spring AOP 的代理机制和自调用失效原因。', 'PROJECT', 'Spring IOC 与 AOP', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '项目里有个切面在同类方法调用时没生效，你排查后发现是代理问题。说说 Spring AOP 的代理机制和自调用失效原因。');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '如何用 AopContext 或自注入解决？', '["JDK/CGLIB 代理差异", "自调用不走代理", "Bean 生命周期与代理创建", "解决方案与副作用"]'
FROM `question_bank` WHERE `question` = '项目里有个切面在同类方法调用时没生效，你排查后发现是代理问题。说说 Spring AOP 的代理机制和自调用失效原因。'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '你写了一个 starter 但业务项目引入后自动配置没生效，如何排查？请结合条件注解和配置加载顺序说明。', 'PROJECT', 'Spring Boot 自动配置', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '你写了一个 starter 但业务项目引入后自动配置没生效，如何排查？请结合条件注解和配置加载顺序说明。');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '如何控制自动配置顺序？', '["自动配置加载机制", "条件注解生效条件", "配置优先级", "排查手段"]'
FROM `question_bank` WHERE `question` = '你写了一个 starter 但业务项目引入后自动配置没生效，如何排查？请结合条件注解和配置加载顺序说明。'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '线上接口突然变慢，CPU 打到 90%，你只有生产权限。请说下从 top 到定位具体代码的排查步骤和常用命令。', 'SCENARIO', '线上 CPU 飙高排查', 'HARD',
       'PUBLIC_MATERIAL', 'JavaGuide 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '线上接口突然变慢，CPU 打到 90%，你只有生产权限。请说下从 top 到定位具体代码的排查步骤和常用命令。');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '如果火焰图显示 GC 线程占比高，下一步看什么？', '["top/pidstat 定位进程线程", "jstack 抓栈与线程状态", "arthas/火焰图工具", "区分业务死循环与 GC"]'
FROM `question_bank` WHERE `question` = '线上接口突然变慢，CPU 打到 90%，你只有生产权限。请说下从 top 到定位具体代码的排查步骤和常用命令。'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '线上页面点击按钮后，先打印了“同步结束”，之后才打印接口返回的数据。请你结合实际执行顺序，说说事件循环里同步代码、微任务和宏任务是怎么排队的？', 'TECH_BASIC', '事件循环与微任务', 'MEDIUM',
       'PUBLIC_MATERIAL', 'web-interview 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '线上页面点击按钮后，先打印了“同步结束”，之后才打印接口返回的数据。请你结合实际执行顺序，说说事件循环里同步代码、微任务和宏任务是怎么排队的？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '如果微任务里继续产生微任务，会不会阻塞页面渲染？', '["同步代码先执行", "微任务在当前宏任务结束后、渲染前清空", "宏任务下一轮执行，微任务可继续入队"]'
FROM `question_bank` WHERE `question` = '线上页面点击按钮后，先打印了“同步结束”，之后才打印接口返回的数据。请你结合实际执行顺序，说说事件循环里同步代码、微任务和宏任务是怎么排队的？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '你在做搜索框联想时，用户连续输入会触发很多请求。请设计一个防抖方案，并说明输入过程中、停止输入后分别会发生什么？', 'SCENARIO', '防抖与节流', 'MEDIUM',
       'PUBLIC_MATERIAL', 'web-interview 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '你在做搜索框联想时，用户连续输入会触发很多请求。请设计一个防抖方案，并说明输入过程中、停止输入后分别会发生什么？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '如果用户一直输入不停止，怎样保证最终也能发出一次请求？', '["防抖延迟执行、重置定时器", "频繁输入不请求，停止后请求", "可加立即执行或最大等待时间"]'
FROM `question_bank` WHERE `question` = '你在做搜索框联想时，用户连续输入会触发很多请求。请设计一个防抖方案，并说明输入过程中、停止输入后分别会发生什么？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '项目里有个循环里用 var 注册事件回调，结果每个回调拿到的都是最后一个值。你当时怎么定位并改成预期行为的？', 'PROJECT', '闭包与作用域', 'MEDIUM',
       'PUBLIC_MATERIAL', 'web-interview 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '项目里有个循环里用 var 注册事件回调，结果每个回调拿到的都是最后一个值。你当时怎么定位并改成预期行为的？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '如果必须保留 var，除了改 let 还有哪些写法？', '["var 函数作用域共享变量", "let 块级作用域每次迭代新绑定", "可用 IIFE 或 bind 固化值"]'
FROM `question_bank` WHERE `question` = '项目里有个循环里用 var 注册事件回调，结果每个回调拿到的都是最后一个值。你当时怎么定位并改成预期行为的？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '你写了一个工具函数被 onclick 直接调用，结果 this 指向了按钮而不是组件实例。请说说你排查 this 绑定时会看哪几种调用方式？', 'SCENARIO', 'this 绑定规则', 'MEDIUM',
       'PUBLIC_MATERIAL', 'web-interview 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '你写了一个工具函数被 onclick 直接调用，结果 this 指向了按钮而不是组件实例。请说说你排查 this 绑定时会看哪几种调用方式？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '箭头函数在这种场景下能解决吗？为什么？', '["默认绑定与隐式绑定", "显式 call/apply/bind", "new 绑定及箭头函数继承外层 this"]'
FROM `question_bank` WHERE `question` = '你写了一个工具函数被 onclick 直接调用，结果 this 指向了按钮而不是组件实例。请说说你排查 this 绑定时会看哪几种调用方式？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '团队封装公共组件时，子类要复用父类方法并扩展字段。请说说你如何用原型链实现继承，以及 constructor 需要注意什么？', 'TECH_BASIC', '原型链与继承', 'MEDIUM',
       'PUBLIC_MATERIAL', 'web-interview 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '团队封装公共组件时，子类要复用父类方法并扩展字段。请说说你如何用原型链实现继承，以及 constructor 需要注意什么？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '组合继承和寄生组合继承区别在哪？', '["子类原型指向父类实例或 Object.create", "修正 constructor 指向子类", "避免原型上引用类型共享问题"]'
FROM `question_bank` WHERE `question` = '团队封装公共组件时，子类要复用父类方法并扩展字段。请说说你如何用原型链实现继承，以及 constructor 需要注意什么？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '你接手一个表单状态对象，里面有多层嵌套和数组。请说说你会怎么做深拷贝，并如何避免循环引用和 Date、RegExp 被拷坏？', 'TECH_BASIC', '深拷贝与浅拷贝', 'HARD',
       'PUBLIC_MATERIAL', 'web-interview 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '你接手一个表单状态对象，里面有多层嵌套和数组。请说说你会怎么做深拷贝，并如何避免循环引用和 Date、RegExp 被拷坏？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '如果对象里有函数或 DOM 节点，你打算怎么处理？', '["区分浅拷贝与递归深拷贝", "用 WeakMap 处理循环引用", "特殊类型单独处理，函数/DOM 通常不深拷"]'
FROM `question_bank` WHERE `question` = '你接手一个表单状态对象，里面有多层嵌套和数组。请说说你会怎么做深拷贝，并如何避免循环引用和 Date、RegExp 被拷坏？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '线上列表页用 Promise.all 并发拉取 30 个接口，部分失败会导致整页空白。你会怎么改造并发控制，让失败不影响其他请求，同时限制同时发起的请求数量？', 'SCENARIO', 'Promise 原理与并发控制', 'MEDIUM',
       'PUBLIC_MATERIAL', 'web-interview 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '线上列表页用 Promise.all 并发拉取 30 个接口，部分失败会导致整页空白。你会怎么改造并发控制，让失败不影响其他请求，同时限制同时发起的请求数量？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '如果失败请求需要按指数退避重试，你会怎么接入现有并发池？', '["Promise.allSettled 或逐个 catch 隔离失败", "实现并发池限制同时请求数", "队列调度与结果汇总"]'
FROM `question_bank` WHERE `question` = '线上列表页用 Promise.all 并发拉取 30 个接口，部分失败会导致整页空白。你会怎么改造并发控制，让失败不影响其他请求，同时限制同时发起的请求数量？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '在 async/await 封装的登录请求里，如果服务端返回 401，你希望统一提示并跳登录页，但组件里还要拿到错误做局部处理。这种错误处理你会怎么分层设计？', 'TECH_BASIC', 'async/await 错误处理', 'MEDIUM',
       'PUBLIC_MATERIAL', 'web-interview 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '在 async/await 封装的登录请求里，如果服务端返回 401，你希望统一提示并跳登录页，但组件里还要拿到错误做局部处理。这种错误处理你会怎么分层设计？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '如果同一个请求既要全局拦截又要局部降级，怎么避免重复弹提示？', '["try/catch 与错误边界", "拦截器统一处理与局部捕获的分层", "错误对象透传与可恢复状态"]'
FROM `question_bank` WHERE `question` = '在 async/await 封装的登录请求里，如果服务端返回 401，你希望统一提示并跳登录页，但组件里还要拿到错误做局部处理。这种错误处理你会怎么分层设计？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '页面首屏白屏时间很长，你怀疑是 JS 执行阻塞了渲染。你会怎么结合浏览器渲染流程定位是主线程任务、样式计算还是合成阶段的问题？', 'SCENARIO', '浏览器渲染流程', 'HARD',
       'PUBLIC_MATERIAL', 'web-interview 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '页面首屏白屏时间很长，你怀疑是 JS 执行阻塞了渲染。你会怎么结合浏览器渲染流程定位是主线程任务、样式计算还是合成阶段的问题？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '如果发现是长任务导致掉帧，你会从哪几个方向拆解优化？', '["解析 HTML/CSS/JS 到布局绘制合成流程", "主线程长任务与渲染阻塞关系", "Performance 面板定位关键阶段"]'
FROM `question_bank` WHERE `question` = '页面首屏白屏时间很长，你怀疑是 JS 执行阻塞了渲染。你会怎么结合浏览器渲染流程定位是主线程任务、样式计算还是合成阶段的问题？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '列表项 hover 时用 JS 改 top 实现位移动画，用户反馈卡顿。你会怎么判断是重排还是重绘引起，并给出不触发重排的替代方案？', 'TECH_BASIC', '重排与重绘', 'MEDIUM',
       'PUBLIC_MATERIAL', 'web-interview 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '列表项 hover 时用 JS 改 top 实现位移动画，用户反馈卡顿。你会怎么判断是重排还是重绘引起，并给出不触发重排的替代方案？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, 'transform 动画为什么通常比 top 动画更流畅，合成层带来哪些代价？', '["重排触发条件与重绘区别", "使用 transform/opacity 走合成", "避免频繁读取布局属性"]'
FROM `question_bank` WHERE `question` = '列表项 hover 时用 JS 改 top 实现位移动画，用户反馈卡顿。你会怎么判断是重排还是重绘引起，并给出不触发重排的替代方案？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '发布新版本后，用户仍看到旧页面且接口返回旧数据。你会怎么排查并设计一套 HTML、静态资源、接口三层协同的 HTTP 缓存策略？', 'PROJECT', 'HTTP 缓存策略', 'HARD',
       'PUBLIC_MATERIAL', 'web-interview 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '发布新版本后，用户仍看到旧页面且接口返回旧数据。你会怎么排查并设计一套 HTML、静态资源、接口三层协同的 HTTP 缓存策略？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '如果 CDN 缓存了旧 HTML，你会用什么手段保证发布后立即生效？', '["强缓存与协商缓存区别", "HTML no-cache、静态资源指纹长缓存", "CDN 刷新与版本化发布"]'
FROM `question_bank` WHERE `question` = '发布新版本后，用户仍看到旧页面且接口返回旧数据。你会怎么排查并设计一套 HTML、静态资源、接口三层协同的 HTTP 缓存策略？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '你负责的后台系统接入了第三方支付回调，需要保证传输安全。你会怎么验证 HTTPS 握手链路是否可靠，并排查证书链或 TLS 版本导致的偶发失败？', 'PROJECT', 'HTTPS 握手与安全', 'HARD',
       'PUBLIC_MATERIAL', 'web-interview 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '你负责的后台系统接入了第三方支付回调，需要保证传输安全。你会怎么验证 HTTPS 握手链路是否可靠，并排查证书链或 TLS 版本导致的偶发失败？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '如果中间人替换证书，浏览器和服务端分别靠什么机制发现？', '["TLS 握手与证书链校验", "TLS 版本与加密套件排查", "HSTS 与中间人攻击防护"]'
FROM `question_bank` WHERE `question` = '你负责的后台系统接入了第三方支付回调，需要保证传输安全。你会怎么验证 HTTPS 握手链路是否可靠，并排查证书链或 TLS 版本导致的偶发失败？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '项目上线后前后端域名不同，登录接口报跨域错误。你会在联调阶段怎么定位并选择方案，为什么？', 'SCENARIO', '跨域方案', 'MEDIUM',
       'PUBLIC_MATERIAL', 'web-interview 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '项目上线后前后端域名不同，登录接口报跨域错误。你会在联调阶段怎么定位并选择方案，为什么？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '带 Cookie 的跨域请求还需要注意什么？', '["能说明同源策略与预检请求", "能对比 CORS、代理、JSONP 的适用场景", "能提到 credentials 与响应头配置"]'
FROM `question_bank` WHERE `question` = '项目上线后前后端域名不同，登录接口报跨域错误。你会在联调阶段怎么定位并选择方案，为什么？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '后台富文本评论上线后出现脚本注入告警，同时有用户反馈表单被伪造提交。你会如何分别处理这两类风险？', 'SCENARIO', 'XSS 与 CSRF 防护', 'HARD',
       'PUBLIC_MATERIAL', 'web-interview 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '后台富文本评论上线后出现脚本注入告警，同时有用户反馈表单被伪造提交。你会如何分别处理这两类风险？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '如果只能改前端，哪些措施有效、哪些必须后端配合？', '["区分 XSS 与 CSRF 攻击路径", "能说出转义、CSP、HttpOnly、CSRF Token 等措施", "明确前后端职责边界"]'
FROM `question_bank` WHERE `question` = '后台富文本评论上线后出现脚本注入告警，同时有用户反馈表单被伪造提交。你会如何分别处理这两类风险？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '你在代码评审里看到同事直接给数组下标赋值，页面没更新。请结合 Vue 响应式原理说明原因和修复方式。', 'TECH_BASIC', 'Vue 响应式原理', 'MEDIUM',
       'PUBLIC_MATERIAL', 'web-interview 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '你在代码评审里看到同事直接给数组下标赋值，页面没更新。请结合 Vue 响应式原理说明原因和修复方式。');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, 'Vue 3 用 Proxy 后这类问题为什么减少？', '["说明依赖收集与派发更新", "指出 Vue 2 对下标赋值和新增属性的限制", "给出 Vue.set 或替换数组等修复方式"]'
FROM `question_bank` WHERE `question` = '你在代码评审里看到同事直接给数组下标赋值，页面没更新。请结合 Vue 响应式原理说明原因和修复方式。'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '一个页面在 created 里发请求、mounted 里操作 DOM，但偶发拿不到最新数据。你会如何梳理生命周期执行顺序来排查？', 'SCENARIO', 'Vue 生命周期', 'MEDIUM',
       'PUBLIC_MATERIAL', 'web-interview 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '一个页面在 created 里发请求、mounted 里操作 DOM，但偶发拿不到最新数据。你会如何梳理生命周期执行顺序来排查？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '父子组件挂载顺序和异步请求完成时机如何影响结果？', '["能说出 created 与 mounted 的差异", "能分析异步请求与渲染时机", "能提出 watch、nextTick 或状态驱动方案"]'
FROM `question_bank` WHERE `question` = '一个页面在 created 里发请求、mounted 里操作 DOM，但偶发拿不到最新数据。你会如何梳理生命周期执行顺序来排查？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '列表删除中间一项后，输入框内容错位。请从 diff 算法和 key 的角度解释原因，并说明你如何改。', 'TECH_BASIC', 'diff 算法与 key', 'MEDIUM',
       'PUBLIC_MATERIAL', 'web-interview 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '列表删除中间一项后，输入框内容错位。请从 diff 算法和 key 的角度解释原因，并说明你如何改。');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '为什么用随机数或索引作 key 也可能出问题？', '["说明同层比较与复用策略", "解释 key 对节点识别的作用", "指出索引 key 在增删排序场景的风险"]'
FROM `question_bank` WHERE `question` = '列表删除中间一项后，输入框内容错位。请从 diff 算法和 key 的角度解释原因，并说明你如何改。'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '你负责一个中后台项目，弹窗和表格组件层级较深。请说说你会如何选组件通信方式，并权衡维护成本。', 'PROJECT', '组件通信方式', 'MEDIUM',
       'PUBLIC_MATERIAL', 'web-interview 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '你负责一个中后台项目，弹窗和表格组件层级较深。请说说你会如何选组件通信方式，并权衡维护成本。');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '如果跨层级状态越来越多，你会何时引入状态管理？', '["能列举 props/emit、provide/inject、事件总线、状态管理", "能结合层级和耦合度做选择", "能说明可维护性与调试成本"]'
FROM `question_bank` WHERE `question` = '你负责一个中后台项目，弹窗和表格组件层级较深。请说说你会如何选组件通信方式，并权衡维护成本。'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '你负责的后台系统从 Vuex 迁移到 Pinia，其中一个购物车模块被三个页面共享，但编辑页需要临时草稿不影响全局。你会如何组织 store 拆分和状态隔离？', 'TECH_BASIC', 'Pinia 与状态管理', 'MEDIUM',
       'PUBLIC_MATERIAL', 'web-interview 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '你负责的后台系统从 Vuex 迁移到 Pinia，其中一个购物车模块被三个页面共享，但编辑页需要临时草稿不影响全局。你会如何组织 store 拆分和状态隔离？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '如果草稿页需要跨路由保留，你会怎么处理？', '["按业务域拆分 store", "草稿与全局状态隔离方式", "是否考虑持久化与重置"]'
FROM `question_bank` WHERE `question` = '你负责的后台系统从 Vuex 迁移到 Pinia，其中一个购物车模块被三个页面共享，但编辑页需要临时草稿不影响全局。你会如何组织 store 拆分和状态隔离？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '线上后台有管理员和普通用户，同一个路由 /orders 对两者展示不同内容。路由守卫里你会怎么设计校验流程，避免刷新后权限判断失效？', 'SCENARIO', '路由守卫与权限', 'MEDIUM',
       'PUBLIC_MATERIAL', 'web-interview 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '线上后台有管理员和普通用户，同一个路由 /orders 对两者展示不同内容。路由守卫里你会怎么设计校验流程，避免刷新后权限判断失效？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '如果权限接口返回很慢，用户看到页面闪烁怎么办？', '["全局前置守卫拦截", "权限数据获取时机", "刷新后重新拉取用户权限"]'
FROM `question_bank` WHERE `question` = '线上后台有管理员和普通用户，同一个路由 /orders 对两者展示不同内容。路由守卫里你会怎么设计校验流程，避免刷新后权限判断失效？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '你接手一个 Vue 项目，首页白屏接近 4 秒，包含首屏图片和第三方 SDK。请说明你会如何定位瓶颈并给出优化方案。', 'PROJECT', '首屏性能优化', 'HARD',
       'PUBLIC_MATERIAL', 'web-interview 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '你接手一个 Vue 项目，首页白屏接近 4 秒，包含首屏图片和第三方 SDK。请说明你会如何定位瓶颈并给出优化方案。');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '优化后你怎么量化首屏变快了？', '["性能指标测量", "资源加载与代码分割", "第三方脚本延迟加载"]'
FROM `question_bank` WHERE `question` = '你接手一个 Vue 项目，首页白屏接近 4 秒，包含首屏图片和第三方 SDK。请说明你会如何定位瓶颈并给出优化方案。'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '商品列表接口一次返回 2 万条数据，直接渲染导致页面卡死。你会如何实现虚拟列表，并处理动态行高和滚动定位？', 'TECH_BASIC', '虚拟列表', 'HARD',
       'PUBLIC_MATERIAL', 'web-interview 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '商品列表接口一次返回 2 万条数据，直接渲染导致页面卡死。你会如何实现虚拟列表，并处理动态行高和滚动定位？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '如果用户快速拖动滚动条，如何避免白屏？', '["可视区域计算", "滚动容器与占位高度", "动态行高测量与缓存"]'
FROM `question_bank` WHERE `question` = '商品列表接口一次返回 2 万条数据，直接渲染导致页面卡死。你会如何实现虚拟列表，并处理动态行高和滚动定位？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '产品要求支持 2GB 视频上传，网络中断后能续传。请设计前后端协作方案，并说明前端如何切片、校验和恢复上传。', 'SCENARIO', '大文件上传与断点续传', 'HARD',
       'PUBLIC_MATERIAL', 'web-interview 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '产品要求支持 2GB 视频上传，网络中断后能续传。请设计前后端协作方案，并说明前端如何切片、校验和恢复上传。');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '如果文件内容变了但文件名没变，续传怎么保证安全？', '["文件切片与并发控制", "分片校验和秒传", "断点记录与恢复"]'
FROM `question_bank` WHERE `question` = '产品要求支持 2GB 视频上传，网络中断后能续传。请设计前后端协作方案，并说明前端如何切片、校验和恢复上传。'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '你负责的 H5 页面偶发白屏，用户反馈无法复现。请说明你会怎么搭建前端错误监控，并确保能定位到具体用户和代码位置？', 'PROJECT', '前端错误监控', 'MEDIUM',
       'PUBLIC_MATERIAL', 'web-interview 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '你负责的 H5 页面偶发白屏，用户反馈无法复现。请说明你会怎么搭建前端错误监控，并确保能定位到具体用户和代码位置？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, 'SourceMap 上传后如何避免源码泄露？', '["全局错误捕获", "用户与上下文信息采集", "SourceMap 与上报策略"]'
FROM `question_bank` WHERE `question` = '你负责的 H5 页面偶发白屏，用户反馈无法复现。请说明你会怎么搭建前端错误监控，并确保能定位到具体用户和代码位置？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '线上客服机器人单轮对话常超 8000 token 报错，用户还在追问历史订单。你会怎么在上下文窗口限制下保住关键信息？', 'SCENARIO', 'Token 与上下文窗口', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide AI 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '线上客服机器人单轮对话常超 8000 token 报错，用户还在追问历史订单。你会怎么在上下文窗口限制下保住关键信息？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '如果摘要本身也持续膨胀，你下一步怎么处理？', '["能估算 token 与窗口余量", "区分系统指令、历史、检索结果优先级", "提出裁剪、摘要或分层记忆策略"]'
FROM `question_bank` WHERE `question` = '线上客服机器人单轮对话常超 8000 token 报错，用户还在追问历史订单。你会怎么在上下文窗口限制下保住关键信息？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '同一个 prompt 上线后，回答一会儿严谨一会儿发散，业务方要求稳定。你会先动哪些采样参数，为什么？', 'TECH_BASIC', '采样参数与输出稳定性', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide AI 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '同一个 prompt 上线后，回答一会儿严谨一会儿发散，业务方要求稳定。你会先动哪些采样参数，为什么？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '温度调低后回答变得模板化，你怎么平衡？', '["说明 temperature、top_p 的作用", "知道稳定性与多样性的取舍", "能结合业务场景给出参数组合"]'
FROM `question_bank` WHERE `question` = '同一个 prompt 上线后，回答一会儿严谨一会儿发散，业务方要求稳定。你会先动哪些采样参数，为什么？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '用户反馈模型编造了并不存在的退款政策，还说得很有依据。你如何在链路里定位并降低这类幻觉？', 'SCENARIO', '幻觉成因与缓解', 'HARD',
       'PUBLIC_MATERIAL', 'JavaGuide AI 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '用户反馈模型编造了并不存在的退款政策，还说得很有依据。你如何在链路里定位并降低这类幻觉？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '你怎么衡量缓解措施上线后的效果？', '["区分配置缺失、检索缺失与模型编造", "提出引用约束、检索增强或拒答策略", "有日志与评测闭环"]'
FROM `question_bank` WHERE `question` = '用户反馈模型编造了并不存在的退款政策，还说得很有依据。你如何在链路里定位并降低这类幻觉？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '模型要调用查订单和退款两个工具，但经常参数不全就发起调用。你会怎么设计 Function Calling 链路？', 'SCENARIO', 'Function Calling 链路', 'HARD',
       'PUBLIC_MATERIAL', 'JavaGuide AI 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '模型要调用查订单和退款两个工具，但经常参数不全就发起调用。你会怎么设计 Function Calling 链路？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '工具返回超时或报错时，链路怎么继续？', '["描述工具 schema 与参数校验", "说明多轮工具调用与结果回填", "有失败重试和兜底处理"]'
FROM `question_bank` WHERE `question` = '模型要调用查订单和退款两个工具，但经常参数不全就发起调用。你会怎么设计 Function Calling 链路？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '下游系统要求模型固定返回 JSON 字段，但线上偶发字段缺失或类型错。你会在哪一层做结构化输出与校验？', 'TECH_BASIC', '结构化输出与校验', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide AI 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '下游系统要求模型固定返回 JSON 字段，但线上偶发字段缺失或类型错。你会在哪一层做结构化输出与校验？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '校验失败后重试仍不合法，你怎么兜底？', '["使用 schema 约束或 JSON mode", "服务端二次校验与类型转换", "失败重试和降级策略"]'
FROM `question_bank` WHERE `question` = '下游系统要求模型固定返回 JSON 字段，但线上偶发字段缺失或类型错。你会在哪一层做结构化输出与校验？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '你做过知识库问答，用户问跨文档对比时答案经常漏召回。请讲你搭建的 RAG 完整链路和当时的取舍。', 'PROJECT', 'RAG 完整链路', 'HARD',
       'PUBLIC_MATERIAL', 'JavaGuide AI 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '你做过知识库问答，用户问跨文档对比时答案经常漏召回。请讲你搭建的 RAG 完整链路和当时的取舍。');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '如果召回率上去了但延迟翻倍，你怎么权衡？', '["覆盖切分、向量化、召回、重排、生成", "说明跨文档召回的难点", "有指标和工程取舍"]'
FROM `question_bank` WHERE `question` = '你做过知识库问答，用户问跨文档对比时答案经常漏召回。请讲你搭建的 RAG 完整链路和当时的取舍。'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '我们有一批产品手册要入库做RAG，文档里既有大段说明又有密集表格，你会怎么切chunk？说说你的取舍。', 'TECH_BASIC', 'Chunk 策略', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide AI 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '我们有一批产品手册要入库做RAG，文档里既有大段说明又有密集表格，你会怎么切chunk？说说你的取舍。');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '如果检索经常把表格切一半导致答非所问，你会怎么改切分规则？', '["按文档结构差异化切分，表格单独处理", "chunk大小与重叠的权衡", "结合检索效果验证并迭代"]'
FROM `question_bank` WHERE `question` = '我们有一批产品手册要入库做RAG，文档里既有大段说明又有密集表格，你会怎么切chunk？说说你的取舍。'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '线上知识库以中文客服问答为主，预算有限，你在选Embedding模型时会拿哪些指标做对比？', 'SCENARIO', 'Embedding 模型选型', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide AI 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '线上知识库以中文客服问答为主，预算有限，你在选Embedding模型时会拿哪些指标做对比？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '如果换模型后召回率涨了但延迟翻倍，你怎么决策？', '["用业务语料构造评测集对比召回", "考虑维度、成本、延迟和部署方式", "关注中文语义与领域适配"]'
FROM `question_bank` WHERE `question` = '线上知识库以中文客服问答为主，预算有限，你在选Embedding模型时会拿哪些指标做对比？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '我们的向量库有百万级chunk，查询延迟偏高，你会怎么调HNSW参数？说下各参数的影响。', 'TECH_BASIC', '向量索引与 HNSW', 'HARD',
       'PUBLIC_MATERIAL', 'JavaGuide AI 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '我们的向量库有百万级chunk，查询延迟偏高，你会怎么调HNSW参数？说下各参数的影响。');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '调参后召回下降明显，你怎么定位是索引还是数据问题？', '["M、efConstruction、efSearch的作用", "召回与延迟的权衡", "结合线上指标做压测调优"]'
FROM `question_bank` WHERE `question` = '我们的向量库有百万级chunk，查询延迟偏高，你会怎么调HNSW参数？说下各参数的影响。'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '用户提问常带口语和简称，纯向量检索效果不稳，你会怎么设计混合检索和分数融合？', 'SCENARIO', '混合检索与融合', 'HARD',
       'PUBLIC_MATERIAL', 'JavaGuide AI 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '用户提问常带口语和简称，纯向量检索效果不稳，你会怎么设计混合检索和分数融合？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '融合权重你怎么定？线上效果不好时怎么调？', '["稀疏与稠密检索互补", "融合方式如RRF或加权", "用评测集和线上反馈调权重"]'
FROM `question_bank` WHERE `question` = '用户提问常带口语和简称，纯向量检索效果不稳，你会怎么设计混合检索和分数融合？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '多轮对话里用户说“那它的价格呢”，直接拿这句去检索很差，你会怎么做Query Rewrite？', 'SCENARIO', 'Query Rewrite', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide AI 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '多轮对话里用户说“那它的价格呢”，直接拿这句去检索很差，你会怎么做Query Rewrite？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '改写引入幻觉或改写失败时，你怎么兜底？', '["结合对话历史补全指代和省略", "改写结果用于检索而非直接回答", "保留原始query做兜底"]'
FROM `question_bank` WHERE `question` = '多轮对话里用户说“那它的价格呢”，直接拿这句去检索很差，你会怎么做Query Rewrite？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '你做的RAG项目里，加Rerank前后效果差多少？当时为什么决定加它？', 'PROJECT', 'Rerank 作用', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide AI 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '你做的RAG项目里，加Rerank前后效果差多少？当时为什么决定加它？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, 'Rerank模型延迟高，线上怎么控制成本？', '["说明Rerank对精排和TopK的提升", "有前后对比数据", "权衡延迟与效果"]'
FROM `question_bank` WHERE `question` = '你做的RAG项目里，加Rerank前后效果差多少？当时为什么决定加它？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '我们有个客服知识库，用户常问跨多份文档的关联问题，比如某产品故障涉及哪些召回公告和维修方案。领导想上GraphRAG，你会先看哪些条件再决定是否采用？', 'SCENARIO', 'GraphRAG 适用场景', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide AI 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '我们有个客服知识库，用户常问跨多份文档的关联问题，比如某产品故障涉及哪些召回公告和维修方案。领导想上GraphRAG，你会先看哪些条件再决定是否采用？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '如果实体关系抽取成本过高，你会如何取舍？', '["多跳/全局聚合类查询识别", "实体关系构建成本评估", "与向量RAG的对比取舍"]'
FROM `question_bank` WHERE `question` = '我们有个客服知识库，用户常问跨多份文档的关联问题，比如某产品故障涉及哪些召回公告和维修方案。领导想上GraphRAG，你会先看哪些条件再决定是否采用？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '你负责的RAG系统上线后，产品经理问“回答到底好没好”，要你给一套可量化的评测方案。你会选哪些指标，怎么把检索和生成分开评？', 'TECH_BASIC', 'RAG 评测指标', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide AI 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '你负责的RAG系统上线后，产品经理问“回答到底好没好”，要你给一套可量化的评测方案。你会选哪些指标，怎么把检索和生成分开评？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '没有标注数据时你如何构造评测集？', '["检索指标Recall/MRR", "生成指标忠实度/相关性", "分阶段归因问题"]'
FROM `question_bank` WHERE `question` = '你负责的RAG系统上线后，产品经理问“回答到底好没好”，要你给一套可量化的评测方案。你会选哪些指标，怎么把检索和生成分开评？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '你写了个Agent跑任务，线上偶尔陷入无限循环烧token。请说说你的Agent Loop怎么设计，终止条件要覆盖哪些情况才不会漏掉或误停？', 'TECH_BASIC', 'Agent Loop 与终止条件', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide AI 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '你写了个Agent跑任务，线上偶尔陷入无限循环烧token。请说说你的Agent Loop怎么设计，终止条件要覆盖哪些情况才不会漏掉或误停？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '如何区分“该继续”和“该停”？', '["最大步数/超时兜底", "任务完成判定信号", "异常与重复动作检测"]'
FROM `question_bank` WHERE `question` = '你写了个Agent跑任务，线上偶尔陷入无限循环烧token。请说说你的Agent Loop怎么设计，终止条件要覆盖哪些情况才不会漏掉或误停？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '同一个任务，用ReAct和Plan-and-Execute跑出来效果差很多。结合你实际场景说说两者在执行流程和适用任务上的区别，什么时候该选哪个？', 'TECH_BASIC', 'ReAct 与 Plan-and-Execute', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide AI 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '同一个任务，用ReAct和Plan-and-Execute跑出来效果差很多。结合你实际场景说说两者在执行流程和适用任务上的区别，什么时候该选哪个？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, 'Plan-and-Execute计划失败后如何重规划？', '["ReAct边想边做", "Plan先规划再执行", "按任务复杂度选型"]'
FROM `question_bank` WHERE `question` = '同一个任务，用ReAct和Plan-and-Execute跑出来效果差很多。结合你实际场景说说两者在执行流程和适用任务上的区别，什么时候该选哪个？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '你的Agent要连续处理一周的客户工单，需要记住用户偏好和历史结论。请设计它的Memory结构，说明短期和长期记忆分别存什么、怎么写入和检索？', 'SCENARIO', 'Agent Memory 设计', 'HARD',
       'PUBLIC_MATERIAL', 'JavaGuide AI 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '你的Agent要连续处理一周的客户工单，需要记住用户偏好和历史结论。请设计它的Memory结构，说明短期和长期记忆分别存什么、怎么写入和检索？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '记忆冲突或过期时怎么处理？', '["短期上下文与长期存储分层", "写入/摘要/检索策略", "一致性与遗忘机制"]'
FROM `question_bank` WHERE `question` = '你的Agent要连续处理一周的客户工单，需要记住用户偏好和历史结论。请设计它的Memory结构，说明短期和长期记忆分别存什么、怎么写入和检索？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '团队要把内部订单、日志查询等工具接给Agent，现在工具散落在各服务。你会怎么用MCP统一接入，协议层要关注哪些约束和风险？', 'SCENARIO', 'MCP 与工具接入', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide AI 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '团队要把内部订单、日志查询等工具接给Agent，现在工具散落在各服务。你会怎么用MCP统一接入，协议层要关注哪些约束和风险？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '工具描述写得不清楚会导致什么问题？', '["MCP Server/Client角色", "工具schema与描述规范", "权限与调用安全"]'
FROM `question_bank` WHERE `question` = '团队要把内部订单、日志查询等工具接给Agent，现在工具散落在各服务。你会怎么用MCP统一接入，协议层要关注哪些约束和风险？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '你们线上有个客服场景用了三个 Agent 分工处理退款、物流和投诉，最近发现用户问题跨两类时经常互相甩锅、重复调用工具。你会怎么设计协作协议来收敛这个问题？', 'SCENARIO', '多 Agent 协作', 'HARD',
       'PUBLIC_MATERIAL', 'JavaGuide AI 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '你们线上有个客服场景用了三个 Agent 分工处理退款、物流和投诉，最近发现用户问题跨两类时经常互相甩锅、重复调用工具。你会怎么设计协作协议来收敛这个问题？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '如果两个 Agent 对同一意图都给出了高置信度判断，你的仲裁逻辑放在哪一层？', '["明确路由/编排者与执行 Agent 的职责边界", "设计意图分流与移交机制避免重复调用", "有冲突仲裁和终止条件"]'
FROM `question_bank` WHERE `question` = '你们线上有个客服场景用了三个 Agent 分工处理退款、物流和投诉，最近发现用户问题跨两类时经常互相甩锅、重复调用工具。你会怎么设计协作协议来收敛这个问题？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '老板要求下周给 Agent 上线前出一份评测报告，但你们只有不到两百条真实对话。在样本这么少的情况下，你会怎么搭评测集并保证结论可信？', 'PROJECT', 'Agent 评测', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide AI 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '老板要求下周给 Agent 上线前出一份评测报告，但你们只有不到两百条真实对话。在样本这么少的情况下，你会怎么搭评测集并保证结论可信？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '评测里如果发现工具调用成功率很高但最终回答差，你怎么定位是哪一环的问题？', '["分层构建评测集覆盖关键路径与边界", "区分过程指标与结果指标", "说明样本扩充或人工标注策略"]'
FROM `question_bank` WHERE `question` = '老板要求下周给 Agent 上线前出一份评测报告，但你们只有不到两百条真实对话。在样本这么少的情况下，你会怎么搭评测集并保证结论可信？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '你维护的一个长对话 Agent 在超过三十轮后开始答非所问，日志显示上下文已经顶到窗口上限。你会怎么做上下文压缩，同时不丢掉关键约束？', 'SCENARIO', '上下文工程与压缩', 'HARD',
       'PUBLIC_MATERIAL', 'JavaGuide AI 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '你维护的一个长对话 Agent 在超过三十轮后开始答非所问，日志显示上下文已经顶到窗口上限。你会怎么做上下文压缩，同时不丢掉关键约束？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '压缩后的摘要如果和用户后来补充的信息冲突，你的优先级规则是什么？', '["区分可丢弃闲聊与必须保留的约束/事实", "采用摘要、结构化记忆或分段检索策略", "有压缩后的一致性校验"]'
FROM `question_bank` WHERE `question` = '你维护的一个长对话 Agent 在超过三十轮后开始答非所问，日志显示上下文已经顶到窗口上限。你会怎么做上下文压缩，同时不丢掉关键约束？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '你们团队多个业务线各自直连不同大模型厂商，最近出现密钥散落、限流打爆和故障切换靠人工的情况。如果让你牵头做统一模型网关，最优先解决哪几件事？', 'PROJECT', '模型网关与调用治理', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide AI 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '你们团队多个业务线各自直连不同大模型厂商，最近出现密钥散落、限流打爆和故障切换靠人工的情况。如果让你牵头做统一模型网关，最优先解决哪几件事？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '网关做多模型路由时，怎么避免把长尾请求都压到最便宜但最慢的那个模型上？', '["统一鉴权与密钥托管", "限流、重试与降级策略", "可观测性与多模型路由"]'
FROM `question_bank` WHERE `question` = '你们团队多个业务线各自直连不同大模型厂商，最近出现密钥散落、限流打爆和故障切换靠人工的情况。如果让你牵头做统一模型网关，最优先解决哪几件事？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '上个季度你们 AI 应用的 Token 账单涨了三倍，但调用量只涨了五成。老板让你一个月内把成本压下来，你会从哪些环节入手并怎么验证效果？', 'BEHAVIOR', 'Token 成本优化', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide AI 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '上个季度你们 AI 应用的 Token 账单涨了三倍，但调用量只涨了五成。老板让你一个月内把成本压下来，你会从哪些环节入手并怎么验证效果？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '如果优化后用户反馈回答变短变敷衍，你怎么在成本和体验之间做取舍？', '["定位成本上涨来源（缓存、重试、长上下文）", "分层模型与提示精简等具体手段", "用单位请求成本等指标验证"]'
FROM `question_bank` WHERE `question` = '上个季度你们 AI 应用的 Token 账单涨了三倍，但调用量只涨了五成。老板让你一个月内把成本压下来，你会从哪些环节入手并怎么验证效果？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '你负责的 Agent 服务要上线一个新版提示词和工具链，之前一次直接全量发布导致回答质量明显下滑。这次你会怎么设计灰度发布和回滚方案？', 'SCENARIO', '灰度发布与回滚', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide AI 题单改写', '大模型按高频考点生成的仿真题面，评分时以岗位知识为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '你负责的 Agent 服务要上线一个新版提示词和工具链，之前一次直接全量发布导致回答质量明显下滑。这次你会怎么设计灰度发布和回滚方案？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '灰度期间哪些指标一旦触发你会立刻回滚，阈值大概怎么定？', '["按流量比例或用户分桶逐步放量", "设定质量与稳定性监控指标作为放量门槛", "具备快速回滚和版本隔离能力"]'
FROM `question_bank` WHERE `question` = '你负责的 Agent 服务要上线一个新版提示词和工具链，之前一次直接全量发布导致回答质量明显下滑。这次你会怎么设计灰度发布和回滚方案？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

-- ========== 行为面试补充（30 题，大模型生成） ==========

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '请讲一次你需推动其他团队配合完成无直接权限的任务，对方以排期紧推脱，你如何推进？', 'BEHAVIOR', '跨团队协作与影响力', 'EASY',
       'PUBLIC_MATERIAL', '大模型按行为面试主题生成', '行为题按 STAR 观察情境、行动与结果；无标准答案，重点看具体程度与反思。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '请讲一次你需推动其他团队配合完成无直接权限的任务，对方以排期紧推脱，你如何推进？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '如果对方始终不配合，你会怎么升级或调整策略？', '["是否主动识别利益相关方并建立沟通", "是否用数据或共同目标说服而非施压", "是否推动落地并复盘结果"]'
FROM `question_bank` WHERE `question` = '请讲一次你需推动其他团队配合完成无直接权限的任务，对方以排期紧推脱，你如何推进？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '请讲一次你接手他人遗留系统或代码，时间紧迫且文档缺失，你如何快速摸清并安全改动？', 'BEHAVIOR', '遗留系统接手与风险控制', 'EASY',
       'PUBLIC_MATERIAL', '大模型按行为面试主题生成', '行为题按 STAR 观察情境、行动与结果；无标准答案，重点看具体程度与反思。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '请讲一次你接手他人遗留系统或代码，时间紧迫且文档缺失，你如何快速摸清并安全改动？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '改动后如何验证没有引入回归问题？', '["是否先梳理调用链与关键路径", "是否通过测试或监控建立安全网", "是否主动补文档或交接机制"]'
FROM `question_bank` WHERE `question` = '请讲一次你接手他人遗留系统或代码，时间紧迫且文档缺失，你如何快速摸清并安全改动？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '请讲一次你和测试就 bug 优先级争执不下、上线在即，你如何沟通并达成一致？', 'BEHAVIOR', '冲突处理与质量意识', 'EASY',
       'PUBLIC_MATERIAL', '大模型按行为面试主题生成', '行为题按 STAR 观察情境、行动与结果；无标准答案，重点看具体程度与反思。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '请讲一次你和测试就 bug 优先级争执不下、上线在即，你如何沟通并达成一致？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '最终如何判断该 bug 是否阻塞上线？', '["是否基于影响范围和用户风险讨论", "是否倾听测试视角而非情绪对抗", "是否形成可执行的结论并跟进"]'
FROM `question_bank` WHERE `question` = '请讲一次你和测试就 bug 优先级争执不下、上线在即，你如何沟通并达成一致？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '请讲一次时间紧任务重，你主动砍范围保交付的经历，当时如何取舍并说服相关方？', 'BEHAVIOR', '优先级取舍与范围管理', 'EASY',
       'PUBLIC_MATERIAL', '大模型按行为面试主题生成', '行为题按 STAR 观察情境、行动与结果；无标准答案，重点看具体程度与反思。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '请讲一次时间紧任务重，你主动砍范围保交付的经历，当时如何取舍并说服相关方？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '被砍掉的部分后来如何补上或交代？', '["是否按业务价值和技术风险排序", "是否提前同步相关方并管理预期", "是否保留后续补齐计划"]'
FROM `question_bank` WHERE `question` = '请讲一次时间紧任务重，你主动砍范围保交付的经历，当时如何取舍并说服相关方？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '请讲一次你犯过的最大技术错误，造成线上或项目影响，你如何补救并防止再犯？', 'BEHAVIOR', '责任担当与复盘改进', 'EASY',
       'PUBLIC_MATERIAL', '大模型按行为面试主题生成', '行为题按 STAR 观察情境、行动与结果；无标准答案，重点看具体程度与反思。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '请讲一次你犯过的最大技术错误，造成线上或项目影响，你如何补救并防止再犯？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '如果当时没人发现，你会主动上报吗？为什么？', '["是否坦诚承认错误并快速止损", "是否分析根因而非只处理表象", "是否落地机制改进避免复发"]'
FROM `question_bank` WHERE `question` = '请讲一次你犯过的最大技术错误，造成线上或项目影响，你如何补救并防止再犯？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '请讲一次你主动接手职责外任务的经历：当时团队最缺人、上线窗口只剩两天，你为何决定揽下，又怎么保证本职不垮？', 'BEHAVIOR', '主动担当与边界管理', 'EASY',
       'PUBLIC_MATERIAL', '大模型按行为面试主题生成', '行为题按 STAR 观察情境、行动与结果；无标准答案，重点看具体程度与反思。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '请讲一次你主动接手职责外任务的经历：当时团队最缺人、上线窗口只剩两天，你为何决定揽下，又怎么保证本职不垮？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '如果重来，你会不会再次主动接手？为什么？', '["主动识别缺口而非等待指派", "评估本职影响并做取舍", "有可验证的结果与复盘"]'
FROM `question_bank` WHERE `question` = '请讲一次你主动接手职责外任务的经历：当时团队最缺人、上线窗口只剩两天，你为何决定揽下，又怎么保证本职不垮？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '请讲一次你拿到一句“先做个大概”的模糊需求：上线日期已定、业务方说不清规则，你怎么逐条澄清并锁定范围？', 'BEHAVIOR', '需求澄清与范围管理', 'EASY',
       'PUBLIC_MATERIAL', '大模型按行为面试主题生成', '行为题按 STAR 观察情境、行动与结果；无标准答案，重点看具体程度与反思。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '请讲一次你拿到一句“先做个大概”的模糊需求：上线日期已定、业务方说不清规则，你怎么逐条澄清并锁定范围？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '澄清后业务方又改口，你当时怎么处理的？', '["主动找关键干系人对齐", "用原型或清单把模糊点具体化", "明确范围边界与变更机制"]'
FROM `question_bank` WHERE `question` = '请讲一次你拿到一句“先做个大概”的模糊需求：上线日期已定、业务方说不清规则，你怎么逐条澄清并锁定范围？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '请讲一次你与上级技术方案不一致、且上线压力很大的经历：你如何提出异议，最后结果如何？', 'BEHAVIOR', '向上沟通与影响', 'EASY',
       'PUBLIC_MATERIAL', '大模型按行为面试主题生成', '行为题按 STAR 观察情境、行动与结果；无标准答案，重点看具体程度与反思。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '请讲一次你与上级技术方案不一致、且上线压力很大的经历：你如何提出异议，最后结果如何？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '如果上级坚持原方案，你会怎么执行？', '["用数据和事实而非情绪表达", "选择合适场合与时机", "接受决策并保持执行力"]'
FROM `question_bank` WHERE `question` = '请讲一次你与上级技术方案不一致、且上线压力很大的经历：你如何提出异议，最后结果如何？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '请讲一次你自学一门新技术并真正落到生产项目的经历：时间紧、没人带，你如何验证可行并说服团队采用？', 'BEHAVIOR', '技术学习与落地', 'EASY',
       'PUBLIC_MATERIAL', '大模型按行为面试主题生成', '行为题按 STAR 观察情境、行动与结果；无标准答案，重点看具体程度与反思。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '请讲一次你自学一门新技术并真正落到生产项目的经历：时间紧、没人带，你如何验证可行并说服团队采用？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '落地后出现过什么问题，你怎么兜底？', '["有明确的学习路径与验证方式", "用小范围试点降低风险", "关注上线后的稳定性与回退"]'
FROM `question_bank` WHERE `question` = '请讲一次你自学一门新技术并真正落到生产项目的经历：时间紧、没人带，你如何验证可行并说服团队采用？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '请讲一次你长期做重复性工作后主动改进的经历：比如反复手工排查或发布，你如何推动自动化并衡量效果？', 'BEHAVIOR', '流程改进与自动化意识', 'EASY',
       'PUBLIC_MATERIAL', '大模型按行为面试主题生成', '行为题按 STAR 观察情境、行动与结果；无标准答案，重点看具体程度与反思。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '请讲一次你长期做重复性工作后主动改进的经历：比如反复手工排查或发布，你如何推动自动化并衡量效果？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '改进带来过风险吗？你怎么控制？', '["识别重复劳动的根因", "方案可量化（耗时、故障率）", "推动落地并沉淀为规范"]'
FROM `question_bank` WHERE `question` = '请讲一次你长期做重复性工作后主动改进的经历：比如反复手工排查或发布，你如何推动自动化并衡量效果？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '请讲一次你与设计师因页面还原度标准不一致而僵持不下、上线日期又临近的经历，你当时具体怎么处理的？', 'BEHAVIOR', '跨职能协作与冲突处理', 'EASY',
       'PUBLIC_MATERIAL', '大模型按行为面试主题生成', '行为题按 STAR 观察情境、行动与结果；无标准答案，重点看具体程度与反思。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '请讲一次你与设计师因页面还原度标准不一致而僵持不下、上线日期又临近的经历，你当时具体怎么处理的？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '如果设计师仍坚持原方案、工期不能延，你会怎么推进？', '["是否主动澄清分歧根源而非情绪对抗", "是否提出可落地的折中或验证方案", "是否兼顾交付时间与用户体验"]'
FROM `question_bank` WHERE `question` = '请讲一次你与设计师因页面还原度标准不一致而僵持不下、上线日期又临近的经历，你当时具体怎么处理的？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '请讲一次你发现后端接口契约影响前端实现，并主动推动后端修改的经历，过程中遇到哪些阻力？', 'BEHAVIOR', '跨团队推动与接口协作', 'EASY',
       'PUBLIC_MATERIAL', '大模型按行为面试主题生成', '行为题按 STAR 观察情境、行动与结果；无标准答案，重点看具体程度与反思。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '请讲一次你发现后端接口契约影响前端实现，并主动推动后端修改的经历，过程中遇到哪些阻力？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '后端最终不同意改时，你如何降级或兜底？', '["是否用数据和影响面说明改动必要性", "是否推动形成书面契约或评审机制", "是否准备兼容或降级方案"]'
FROM `question_bank` WHERE `question` = '请讲一次你发现后端接口契约影响前端实现，并主动推动后端修改的经历，过程中遇到哪些阻力？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '请讲一次线上出现浏览器兼容性事故后的复盘经历，你如何定位根因并推动改进，避免再次发生？', 'BEHAVIOR', '线上事故复盘与质量改进', 'EASY',
       'PUBLIC_MATERIAL', '大模型按行为面试主题生成', '行为题按 STAR 观察情境、行动与结果；无标准答案，重点看具体程度与反思。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '请讲一次线上出现浏览器兼容性事故后的复盘经历，你如何定位根因并推动改进，避免再次发生？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '复盘结论中哪一项落地最难，你怎么保证执行？', '["是否快速止血并准确定位根因", "是否区分个人失误与流程缺陷", "是否落地检测、监控或规范改进"]'
FROM `question_bank` WHERE `question` = '请讲一次线上出现浏览器兼容性事故后的复盘经历，你如何定位根因并推动改进，避免再次发生？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '请讲一次你接手他人遗留前端项目、文档缺失且临近交付的经历，你如何快速摸清代码并保证稳定交付？', 'BEHAVIOR', '遗留项目接手与风险控制', 'EASY',
       'PUBLIC_MATERIAL', '大模型按行为面试主题生成', '行为题按 STAR 观察情境、行动与结果；无标准答案，重点看具体程度与反思。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '请讲一次你接手他人遗留前端项目、文档缺失且临近交付的经历，你如何快速摸清代码并保证稳定交付？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '你如何判断哪些旧代码可以重构、哪些必须保持不动？', '["是否有步骤地梳理依赖与关键路径", "是否先补测试或监控再改动", "是否控制重构范围与交付风险"]'
FROM `question_bank` WHERE `question` = '请讲一次你接手他人遗留前端项目、文档缺失且临近交付的经历，你如何快速摸清代码并保证稳定交付？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '请讲一次工期被压缩时，你与产品经理逐项砍需求或调整范围的经历，你依据什么做取舍？', 'BEHAVIOR', '需求优先级与范围管理', 'EASY',
       'PUBLIC_MATERIAL', '大模型按行为面试主题生成', '行为题按 STAR 观察情境、行动与结果；无标准答案，重点看具体程度与反思。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '请讲一次工期被压缩时，你与产品经理逐项砍需求或调整范围的经历，你依据什么做取舍？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '被砍掉的需求后来出问题，你如何回应？', '["是否用用户价值和实现成本支撑取舍", "是否形成明确的范围与验收共识", "是否预留风险缓冲和后续计划"]'
FROM `question_bank` WHERE `question` = '请讲一次工期被压缩时，你与产品经理逐项砍需求或调整范围的经历，你依据什么做取舍？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '请讲一次你推动团队引入新前端工具或编码规范的经历，当时团队有抵触且排期紧张，你是怎么推进落地的？', 'BEHAVIOR', '技术影响力与推动变革', 'EASY',
       'PUBLIC_MATERIAL', '大模型按行为面试主题生成', '行为题按 STAR 观察情境、行动与结果；无标准答案，重点看具体程度与反思。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '请讲一次你推动团队引入新前端工具或编码规范的经历，当时团队有抵触且排期紧张，你是怎么推进落地的？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '如果核心成员始终不接受，你会怎么调整策略？', '["是否先量化问题与收益再沟通", "是否用试点或小范围验证降低阻力", "是否处理了抵触情绪并跟进落地效果"]'
FROM `question_bank` WHERE `question` = '请讲一次你推动团队引入新前端工具或编码规范的经历，当时团队有抵触且排期紧张，你是怎么推进落地的？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '请讲一次你和产品经理就交互方案产生明显分歧的经历，当时上线时间很紧，你如何沟通并最终定方案？', 'BEHAVIOR', '跨职能沟通与需求权衡', 'EASY',
       'PUBLIC_MATERIAL', '大模型按行为面试主题生成', '行为题按 STAR 观察情境、行动与结果；无标准答案，重点看具体程度与反思。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '请讲一次你和产品经理就交互方案产生明显分歧的经历，当时上线时间很紧，你如何沟通并最终定方案？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '你如何判断最终方案是技术妥协还是产品妥协？', '["是否基于用户目标和数据而非个人偏好争论", "是否提出可替代方案或分阶段实现", "是否在压力下保持协作并推动决策"]'
FROM `question_bank` WHERE `question` = '请讲一次你和产品经理就交互方案产生明显分歧的经历，当时上线时间很紧，你如何沟通并最终定方案？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '请讲一次你为项目学习新前端框架并迁移旧代码的经历，当时旧代码复杂且交付期近，你如何拆解和推进？', 'BEHAVIOR', '技术学习与遗留系统迁移', 'EASY',
       'PUBLIC_MATERIAL', '大模型按行为面试主题生成', '行为题按 STAR 观察情境、行动与结果；无标准答案，重点看具体程度与反思。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '请讲一次你为项目学习新前端框架并迁移旧代码的经历，当时旧代码复杂且交付期近，你如何拆解和推进？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '迁移过程中你如何保证旧功能不被破坏？', '["是否有清晰的学习路径和验证方式", "是否制定渐进式迁移与回滚策略", "是否用测试或监控保障迁移质量"]'
FROM `question_bank` WHERE `question` = '请讲一次你为项目学习新前端框架并迁移旧代码的经历，当时旧代码复杂且交付期近，你如何拆解和推进？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '请讲一次代码评审中你和同事对实现方案有分歧的经历，当时对方坚持己见，你如何推进评审结束？', 'BEHAVIOR', '代码评审与冲突处理', 'EASY',
       'PUBLIC_MATERIAL', '大模型按行为面试主题生成', '行为题按 STAR 观察情境、行动与结果；无标准答案，重点看具体程度与反思。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '请讲一次代码评审中你和同事对实现方案有分歧的经历，当时对方坚持己见，你如何推进评审结束？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '如果事后证明对方方案更好，你会怎么做？', '["是否聚焦代码质量与可维护性而非输赢", "是否用事实、规范或示例说服对方", "是否愿意升级讨论或接受合理妥协"]'
FROM `question_bank` WHERE `question` = '请讲一次代码评审中你和同事对实现方案有分歧的经历，当时对方坚持己见，你如何推进评审结束？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '请讲一次你的失误导致线上问题的经历，当时影响面在扩大，你第一时间做了什么、事后又如何复盘改进？', 'BEHAVIOR', '责任担当与线上问题复盘', 'EASY',
       'PUBLIC_MATERIAL', '大模型按行为面试主题生成', '行为题按 STAR 观察情境、行动与结果；无标准答案，重点看具体程度与反思。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '请讲一次你的失误导致线上问题的经历，当时影响面在扩大，你第一时间做了什么、事后又如何复盘改进？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '你如何确保同类问题不再发生？', '["是否第一时间止损并透明沟通", "是否主动承担责任而非推诿", "是否形成可执行的改进与预防措施"]'
FROM `question_bank` WHERE `question` = '请讲一次你的失误导致线上问题的经历，当时影响面在扩大，你第一时间做了什么、事后又如何复盘改进？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '业务方要求一周内上线AI功能，你当时如何评估风险并做取舍？请讲一次具体经历。', 'BEHAVIOR', '风险识别与优先级取舍', 'EASY',
       'PUBLIC_MATERIAL', '大模型按行为面试主题生成', '行为题按 STAR 观察情境、行动与结果；无标准答案，重点看具体程度与反思。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '业务方要求一周内上线AI功能，你当时如何评估风险并做取舍？请讲一次具体经历。');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '如果业务方坚持不缩减范围，你会怎么调整方案？', '["是否说出具体风险维度（质量、合规、依赖、回滚）", "是否体现与业务方的显性沟通和取舍依据", "是否给出可执行的降级或分阶段上线方案"]'
FROM `question_bank` WHERE `question` = '业务方要求一周内上线AI功能，你当时如何评估风险并做取舍？请讲一次具体经历。'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '评测集或标注人力明显不足时，你如何保证上线判断不被拖延？请讲一次具体经历。', 'BEHAVIOR', '资源受限下的质量保障', 'EASY',
       'PUBLIC_MATERIAL', '大模型按行为面试主题生成', '行为题按 STAR 观察情境、行动与结果；无标准答案，重点看具体程度与反思。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '评测集或标注人力明显不足时，你如何保证上线判断不被拖延？请讲一次具体经历。');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '你如何证明缩小后的评测集仍然可信？', '["是否提出分层抽样或小样本高价值评测策略", "是否体现自动化或众包等替代资源手段", "是否说明风险边界和上线后监控补偿"]'
FROM `question_bank` WHERE `question` = '评测集或标注人力明显不足时，你如何保证上线判断不被拖延？请讲一次具体经历。'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '跨团队拿不到数据权限导致项目卡住，你当时具体怎么推动？请讲一次经历。', 'BEHAVIOR', '跨团队协作与影响力', 'EASY',
       'PUBLIC_MATERIAL', '大模型按行为面试主题生成', '行为题按 STAR 观察情境、行动与结果；无标准答案，重点看具体程度与反思。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '跨团队拿不到数据权限导致项目卡住，你当时具体怎么推动？请讲一次经历。');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '对方最终同意的关键因素是什么？', '["是否识别对方顾虑（合规、成本、责任）", "是否找到共同目标或上级对齐机制", "是否推动出临时方案或替代数据路径"]'
FROM `question_bank` WHERE `question` = '跨团队拿不到数据权限导致项目卡住，你当时具体怎么推动？请讲一次经历。'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '与算法团队在职责边界上出现分歧、互相觉得该对方做时，你如何处理？请讲一次。', 'BEHAVIOR', '职责边界与协作机制', 'EASY',
       'PUBLIC_MATERIAL', '大模型按行为面试主题生成', '行为题按 STAR 观察情境、行动与结果；无标准答案，重点看具体程度与反思。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '与算法团队在职责边界上出现分歧、互相觉得该对方做时，你如何处理？请讲一次。');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '边界最终是如何书面化或固化下来的？', '["是否先澄清目标而非争职责", "是否提出接口或交付物划分方案", "是否建立后续避免复发的机制"]'
FROM `question_bank` WHERE `question` = '与算法团队在职责边界上出现分歧、互相觉得该对方做时，你如何处理？请讲一次。'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '模型效果不达预期、业务方当面质疑时，你如何回应并推进？请讲一次具体经历。', 'BEHAVIOR', '问题归因与预期管理', 'EASY',
       'PUBLIC_MATERIAL', '大模型按行为面试主题生成', '行为题按 STAR 观察情境、行动与结果；无标准答案，重点看具体程度与反思。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '模型效果不达预期、业务方当面质疑时，你如何回应并推进？请讲一次具体经历。');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '你用什么数据说服对方接受当前方案？', '["是否用数据拆解差距来源", "是否管理预期并给出迭代路线", "是否体现对业务场景约束的理解"]'
FROM `question_bank` WHERE `question` = '模型效果不达预期、业务方当面质疑时，你如何回应并推进？请讲一次具体经历。'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '请讲一次检索索引损坏导致线上事故的经历：故障是怎么暴露的，你当时在多短时间内做了什么决定？', 'BEHAVIOR', '线上故障应急处理与根因定位', 'EASY',
       'PUBLIC_MATERIAL', '大模型按行为面试主题生成', '行为题按 STAR 观察情境、行动与结果；无标准答案，重点看具体程度与反思。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '请讲一次检索索引损坏导致线上事故的经历：故障是怎么暴露的，你当时在多短时间内做了什么决定？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '如果当时无法快速恢复，你会怎样向业务方同步和止损？', '["能清晰描述故障发现路径和影响范围判断", "讲出临时止损与根因修复的优先级取舍", "有可复用的预防措施或监控改进"]'
FROM `question_bank` WHERE `question` = '请讲一次检索索引损坏导致线上事故的经历：故障是怎么暴露的，你当时在多短时间内做了什么决定？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '请讲一次你推动团队接受新 AI 工具或流程时，遇到最大阻力的一次：谁反对，你如何说服？', 'BEHAVIOR', '技术推动与跨团队影响', 'EASY',
       'PUBLIC_MATERIAL', '大模型按行为面试主题生成', '行为题按 STAR 观察情境、行动与结果；无标准答案，重点看具体程度与反思。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '请讲一次你推动团队接受新 AI 工具或流程时，遇到最大阻力的一次：谁反对，你如何说服？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '如果试点效果不明显，你会怎样调整推进策略？', '["能识别阻力背后的真实顾虑", "有试点、数据或小范围验证的推动方法", "关注落地后的采用率和反馈闭环"]'
FROM `question_bank` WHERE `question` = '请讲一次你推动团队接受新 AI 工具或流程时，遇到最大阻力的一次：谁反对，你如何说服？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '请讲一次需求方频繁改需求、已影响交付节奏的经历：你当时如何界定范围并推进落地？', 'BEHAVIOR', '需求管理与干系人沟通', 'EASY',
       'PUBLIC_MATERIAL', '大模型按行为面试主题生成', '行为题按 STAR 观察情境、行动与结果；无标准答案，重点看具体程度与反思。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '请讲一次需求方频繁改需求、已影响交付节奏的经历：你当时如何界定范围并推进落地？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '如果对方坚持不改排期，你会怎样处理？', '["能区分需求变更的价值与紧急度", "有明确的变更评估和沟通机制", "在压力下仍能守住交付质量底线"]'
FROM `question_bank` WHERE `question` = '请讲一次需求方频繁改需求、已影响交付节奏的经历：你当时如何界定范围并推进落地？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '请讲一次你带新人或做技术分享时，对方理解困难或反馈不佳的经历：你如何调整？', 'BEHAVIOR', '知识传递与团队培养', 'EASY',
       'PUBLIC_MATERIAL', '大模型按行为面试主题生成', '行为题按 STAR 观察情境、行动与结果；无标准答案，重点看具体程度与反思。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '请讲一次你带新人或做技术分享时，对方理解困难或反馈不佳的经历：你如何调整？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '你后来如何验证对方真的掌握了？', '["能根据受众调整表达和节奏", "有结构化拆解和实例支撑", "关注学习效果而非单向输出"]'
FROM `question_bank` WHERE `question` = '请讲一次你带新人或做技术分享时，对方理解困难或反馈不佳的经历：你如何调整？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '请讲一次你主导但最终失败的项目复盘：你当时最关键的误判是什么，后来怎么改？', 'BEHAVIOR', '复盘反思与持续改进', 'EASY',
       'PUBLIC_MATERIAL', '大模型按行为面试主题生成', '行为题按 STAR 观察情境、行动与结果；无标准答案，重点看具体程度与反思。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '请讲一次你主导但最终失败的项目复盘：你当时最关键的误判是什么，后来怎么改？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '如果重来一次，你会在哪个节点做出不同决策？', '["能坦诚归因到自身决策而非外部因素", "复盘有具体行动项和后续验证", "体现出对不确定性的预判改进"]'
FROM `question_bank` WHERE `question` = '请讲一次你主导但最终失败的项目复盘：你当时最关键的误判是什么，后来怎么改？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);
