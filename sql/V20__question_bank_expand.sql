-- ====================================================
-- V20: 三岗题库扩充（每岗 +18 题，仿真题面）
--
-- 题源：JavaGuide（Java 并发/MySQL/Redis/LLM/RAG/Agent 面试题）、
--       web-interview 前端题库、2026 前端高频题、牛客面经。
-- 题面按“面试官口头提问”改写：带场景、带约束、可追问，不直接搬运八股标题。
-- 幂等：题目按 question 判重，岗位关联用 ON DUPLICATE KEY UPDATE。
-- ====================================================
USE interview_ai;

-- ==================== Java 后端（18 题） ====================

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '线上服务堆内存持续上涨但没有 OOM，你怎么判断是内存泄漏还是缓存没设上限？', 'TECH_BASIC', 'JVM 内存排查', 'HARD',
       'PUBLIC_MATERIAL', 'JavaGuide JVM/并发面试题', '先看 GC 后老年代是否回落、Full GC 频率与堆 dump 的对象分布；区分“对象一直存活”（泄漏/缓存无上限）与“分配速率过高”。工具链：jstat、jmap、MAT/arthas。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '线上服务堆内存持续上涨但没有 OOM，你怎么判断是内存泄漏还是缓存没设上限？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 1, '追问：dump 文件几个 G，你第一步看什么？怎么确认哪个对象在泄漏？',
       '["是否先区分泄漏与容量不足", "工具链是否具体", "能否说出对象分布与引用链", "有没有止损动作"]'
FROM `question_bank` WHERE `question` = '线上服务堆内存持续上涨但没有 OOM，你怎么判断是内存泄漏还是缓存没设上限？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT 'HashMap 在 JDK 8 里为什么要引入红黑树？扩容时链表是怎么迁移的？', 'TECH_BASIC', '集合与并发', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide Java 集合面试题', '链表长度到 8 且容量到 64 才树化，退化阈值 6；扩容按 hash 高位拆分高低位链表，避免重新计算 hash；树化是为极端哈希冲突兜底。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = 'HashMap 在 JDK 8 里为什么要引入红黑树？扩容时链表是怎么迁移的？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '追问：为什么树化阈值是 8 和 6，不是同一个数？',
       '["树化条件说全（长度+容量）", "扩容高低位拆分讲清", "知道退化阈值", "能解释阈值设计原因"]'
FROM `question_bank` WHERE `question` = 'HashMap 在 JDK 8 里为什么要引入红黑树？扩容时链表是怎么迁移的？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT 'synchronized 和 ReentrantLock 在你们项目里怎么选？synchronized 的锁升级过程说下。', 'TECH_BASIC', '并发编程', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide Java 并发面试题', 'synchronized 由 JVM 管理，无锁→偏向→轻量级→重量级；ReentrantLock 支持可中断、超时、公平锁与多条件队列，需手动释放。选择看是否需要高级特性。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = 'synchronized 和 ReentrantLock 在你们项目里怎么选？synchronized 的锁升级过程说下。');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '追问：偏向锁在什么情况下会撤销？撤销代价是什么？',
       '["锁升级四阶段顺序正确", "两者能力差异说清", "结合项目选型", "知道手动释放风险"]'
FROM `question_bank` WHERE `question` = 'synchronized 和 ReentrantLock 在你们项目里怎么选？synchronized 的锁升级过程说下。'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '一条 SQL 明明走了索引还是很慢，你会看哪些地方？', 'TECH_BASIC', 'MySQL 优化', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide MySQL 面试题', '看执行计划 type/rows/filtered、回表次数、排序与临时表、锁等待、返回数据量；可能是索引选择性差、回表过多、深分页或统计信息过期。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '一条 SQL 明明走了索引还是很慢，你会看哪些地方？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 1, '追问：覆盖索引怎么判断？深分页你怎么改？',
       '["会看执行计划关键列", "能区分回表与排序代价", "提到统计信息/锁等待", "给出可执行优化"]'
FROM `question_bank` WHERE `question` = '一条 SQL 明明走了索引还是很慢，你会看哪些地方？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT 'Redis 的 RDB 和 AOF 同时开启，重启时优先用哪个？为什么？', 'TECH_BASIC', 'Redis 持久化', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide Redis 面试题', 'AOF 通常优先，因为数据更完整；AOF 重写与 RDB 混合持久化（4.0+）兼顾恢复速度与完整性；需说明 fsync 策略对丢失窗口的影响。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = 'Redis 的 RDB 和 AOF 同时开启，重启时优先用哪个？为什么？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '追问：appendfsync 三种策略分别丢多少数据？你们怎么选？',
       '["恢复优先级正确", "能解释完整性差异", "知道混合持久化", "结合业务容忍度"]'
FROM `question_bank` WHERE `question` = 'Redis 的 RDB 和 AOF 同时开启，重启时优先用哪个？为什么？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT 'Spring 的 @Transactional 在什么情况下会失效？你们项目踩过吗？', 'TECH_BASIC', 'Spring 事务', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide Spring 面试题', '同类内部调用绕过代理、方法非 public、异常被吞或非 RuntimeException 未配置 rollbackFor、多线程、数据库引擎不支持事务；自调用可用 AopContext 或拆分服务。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = 'Spring 的 @Transactional 在什么情况下会失效？你们项目踩过吗？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 1, '追问：同类调用为什么失效？你们怎么验证事务真的回滚了？',
       '["代理机制讲清", "失效场景覆盖三类以上", "提到 rollbackFor", "有验证手段"]'
FROM `question_bank` WHERE `question` = 'Spring 的 @Transactional 在什么情况下会失效？你们项目踩过吗？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '大促前压测通过，上线后 TP99 翻了三倍但 CPU 不高，你会怎么定位？', 'SCENARIO', '性能排查', 'HARD',
       'PUBLIC_MATERIAL', '牛客面经（字节/网易）场景整理', 'CPU 不高说明瓶颈多在等待：连接池、锁竞争、下游 RT、GC、磁盘 IO、线程池队列积压；对比压测与生产的流量结构、数据量、缓存命中率差异。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '大促前压测通过，上线后 TP99 翻了三倍但 CPU 不高，你会怎么定位？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 1, '追问：压测环境和生产最大的差异是什么？你怎么让压测更可信？',
       '["能从 CPU 不高推断等待型瓶颈", "排查顺序分层", "对比压测与生产差异", "有止血与验证"]'
FROM `question_bank` WHERE `question` = '大促前压测通过，上线后 TP99 翻了三倍但 CPU 不高，你会怎么定位？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '消息队列积压了几十万条，消费端加机器还是追不上，你会怎么处理？', 'SCENARIO', '消息队列', 'HARD',
       'PUBLIC_MATERIAL', 'JavaGuide 消息队列面试题', '先看是消费慢还是生产突增；消费慢看单条耗时、批量大小、线程模型、下游依赖；可临时扩分区与消费者、提高批量、降级非核心逻辑；同时评估消息顺序与重复消费。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '消息队列积压了几十万条，消费端加机器还是追不上，你会怎么处理？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '追问：扩消费者为什么可能无效？分区数和消费并发是什么关系？',
       '["先判断积压原因", "知道分区数限制并发", "有降级与批量手段", "考虑重复与顺序"]'
FROM `question_bank` WHERE `question` = '消息队列积压了几十万条，消费端加机器还是追不上，你会怎么处理？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '缓存上线后命中率只有 30%，你会从哪些方面排查和优化？', 'SCENARIO', '缓存命中率', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide Redis 面试题 + 项目场景', '看 key 设计是否分散、过期时间是否过短、是否存在批量穿透、缓存与查询条件是否一致、是否有大 key 或热 key；优化包括预热、合理 TTL、本地缓存、批量查询。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '缓存上线后命中率只有 30%，你会从哪些方面排查和优化？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '追问：命中率低但数据库没压力，可能是什么原因？',
       '["能从 key/TTL/查询条件排查", "区分穿透与分散", "有预热与本地缓存手段", "用数据验证"]'
FROM `question_bank` WHERE `question` = '缓存上线后命中率只有 30%，你会从哪些方面排查和优化？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '数据库连接池被打满、接口大面积超时，你的止血顺序是什么？', 'SCENARIO', '连接池', 'HARD',
       'PUBLIC_MATERIAL', '牛客面经（途虎/字节）场景整理', '先限流或摘除异常实例止血，再看慢 SQL 与长事务、连接泄漏（未关闭）、连接池参数；排查是否有下游拖死；恢复后补监控与超时配置。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '数据库连接池被打满、接口大面积超时，你的止血顺序是什么？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 1, '追问：怎么判断是连接泄漏而不是流量突增？',
       '["先止血后定位", "能列连接占用原因", "区分泄漏与流量", "恢复后补监控"]'
FROM `question_bank` WHERE `question` = '数据库连接池被打满、接口大面积超时，你的止血顺序是什么？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '你简历里的订单服务，QPS 峰值多少？瓶颈在哪一层，你是怎么验证的？', 'PROJECT', '项目深挖', 'MEDIUM',
       'PUBLIC_MATERIAL', '面经项目深挖整理', '考察量级真实性、瓶颈定位方法（压测/监控/链路追踪）、优化前后数据对比；避免只报数字不说依据。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '你简历里的订单服务，QPS 峰值多少？瓶颈在哪一层，你是怎么验证的？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 1, '追问：这个 QPS 是单机还是集群？压测工具和场景怎么设的？',
       '["数字有依据", "瓶颈定位方法具体", "有优化前后对比", "能说清压测条件"]'
FROM `question_bank` WHERE `question` = '你简历里的订单服务，QPS 峰值多少？瓶颈在哪一层，你是怎么验证的？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '支付回调重复投递且两次金额不一致，你的幂等方案怎么处理这种情况？', 'PROJECT', '幂等设计', 'HARD',
       'PUBLIC_MATERIAL', '面经项目深挖 + JavaGuide 幂等整理', '业务唯一键 + 状态机；金额不一致要告警并进入人工核对，不能简单按第一次结果返回；需说明去重表、唯一约束与补偿。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '支付回调重复投递且两次金额不一致，你的幂等方案怎么处理这种情况？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '追问：去重表放在哪个库？事务边界怎么划？',
       '["唯一键选得合理", "金额不一致有专门处理", "状态机与补偿讲清", "知道告警与人工兜底"]'
FROM `question_bank` WHERE `question` = '支付回调重复投递且两次金额不一致，你的幂等方案怎么处理这种情况？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '你说用 Redis 做了缓存，key 是怎么设计的？过期时间依据什么定的？', 'PROJECT', '缓存设计', 'MEDIUM',
       'PUBLIC_MATERIAL', '面经项目深挖整理', 'key 要有业务前缀、维度与版本；TTL 依据数据变更频率与一致性容忍度；要考虑雪崩打散、热 key、大 key 与序列化方式。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '你说用 Redis 做了缓存，key 是怎么设计的？过期时间依据什么定的？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 2, '追问：如果这个 key 突然变成热 key，你怎么发现、怎么处理？',
       '["key 结构有业务含义", "TTL 有依据", "考虑雪崩与热 key", "序列化与容量"]'
FROM `question_bank` WHERE `question` = '你说用 Redis 做了缓存，key 是怎么设计的？过期时间依据什么定的？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '项目里做过表结构变更或数据迁移吗？怎么保证不停机、不出错？', 'PROJECT', '数据迁移', 'HARD',
       'PUBLIC_MATERIAL', '面经项目深挖整理', '考察兼容性方案（双写/影子表/灰度）、回滚预案、数据校验（行数与抽样比对）、锁表风险与大表 DDL 工具。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '项目里做过表结构变更或数据迁移吗？怎么保证不停机、不出错？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 3, '追问：迁移到一半发现数据对不上，你怎么回滚？',
       '["有兼容与灰度方案", "回滚预案具体", "数据校验方法可执行", "知道锁表风险"]'
FROM `question_bank` WHERE `question` = '项目里做过表结构变更或数据迁移吗？怎么保证不停机、不出错？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '讲一次你上线后才发现问题的经历：怎么发现的、怎么止损、最后补了什么？', 'BEHAVIOR', '线上复盘', 'EASY',
       'PUBLIC_MATERIAL', '面经行为面试整理', '考察发现渠道（监控/用户反馈）、止损动作、根因、后续改进（监控/流程/测试），以及个人承担的部分。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '讲一次你上线后才发现问题的经历：怎么发现的、怎么止损、最后补了什么？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 3, '追问：如果当时没有监控告警，你会怎么发现？',
       '["发现渠道具体", "止损优先", "根因分析到位", "有可落地的改进"]'
FROM `question_bank` WHERE `question` = '讲一次你上线后才发现问题的经历：怎么发现的、怎么止损、最后补了什么？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '需求临时变更导致排期不够，你怎么和产品沟通、怎么保证交付？', 'BEHAVIOR', '需求沟通', 'EASY',
       'PUBLIC_MATERIAL', '面经行为面试整理', '考察影响面评估（工作量/依赖/风险）、给选项而非直接拒绝、砍范围保核心、同步上级与留痕。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '需求临时变更导致排期不够，你怎么和产品沟通、怎么保证交付？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 3, '追问：如果产品坚持全都要，你怎么办？',
       '["先评估影响面", "给方案与选项", "保核心范围", "同步与留痕"]'
FROM `question_bank` WHERE `question` = '需求临时变更导致排期不够，你怎么和产品沟通、怎么保证交付？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '你和同事在技术方案上有分歧，最后是怎么定的？', 'BEHAVIOR', '技术协作', 'EASY',
       'PUBLIC_MATERIAL', '面经行为面试整理', '考察是否用数据/原型/小实验解决分歧，是否尊重决策机制，是否复盘；避免“谁声音大听谁的”。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '你和同事在技术方案上有分歧，最后是怎么定的？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 3, '追问：如果最后采用了对方的方案，但上线后出了问题，你怎么面对？',
       '["用证据而非情绪", "有验证或试点", "尊重决策机制", "能复盘"]'
FROM `question_bank` WHERE `question` = '你和同事在技术方案上有分歧，最后是怎么定的？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '讲一次你主动做的优化，但收益不明显，你怎么复盘？', 'BEHAVIOR', '复盘能力', 'EASY',
       'PUBLIC_MATERIAL', '面经行为面试整理', '考察目标设定、度量方式、收益不达预期的原因分析、是否及时止损、沉淀了什么。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '讲一次你主动做的优化，但收益不明显，你怎么复盘？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'JAVA_BACKEND', 3, '追问：如果重来一次，你会在哪一步做得不一样？',
       '["目标与度量清楚", "能承认判断失误", "有止损意识", "复盘可迁移"]'
FROM `question_bank` WHERE `question` = '讲一次你主动做的优化，但收益不明显，你怎么复盘？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

-- ==================== Web 前端（18 题） ====================

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '你在项目里什么地方用了闭包？它为什么可能导致内存泄漏，怎么避免？', 'TECH_BASIC', '闭包与内存', 'MEDIUM',
       'PUBLIC_MATERIAL', 'web-interview 前端题库（JS 系列）', '闭包保留外层作用域引用；常见泄漏场景是事件监听、定时器、缓存未清理；解决靠解绑、置空、WeakMap/WeakRef。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '你在项目里什么地方用了闭包？它为什么可能导致内存泄漏，怎么避免？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 1, '追问：WeakMap 为什么能避免泄漏？它和 Map 的区别是什么？',
       '["能举真实使用场景", "说清引用保留机制", "知道常见泄漏点", "有具体避免手段"]'
FROM `question_bank` WHERE `question` = '你在项目里什么地方用了闭包？它为什么可能导致内存泄漏，怎么避免？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT 'instanceof 的查找过程说下，class 继承和原型继承在底层有什么区别？', 'TECH_BASIC', '原型与继承', 'MEDIUM',
       'PUBLIC_MATERIAL', 'web-interview 前端题库（JS 系列）', 'instanceof 沿原型链向上查找 constructor.prototype；class 继承本质仍是原型链，但通过 extends/super 建立两层链并继承静态方法。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = 'instanceof 的查找过程说下，class 继承和原型继承在底层有什么区别？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '追问：class 继承后，子类实例的原型链上有哪几层？',
       '["原型链查找讲清", "知道 constructor 指向", "class 底层机制准确", "能画链路"]'
FROM `question_bank` WHERE `question` = 'instanceof 的查找过程说下，class 继承和原型继承在底层有什么区别？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '要同时发 100 个请求但只允许 5 个并发，你会怎么写？失败一个要不要整体失败？', 'TECH_BASIC', 'Promise 并发控制', 'MEDIUM',
       'PUBLIC_MATERIAL', 'web-interview 前端题库（ES6 系列）', '用任务队列 + 计数器控制并发；Promise.all 快速失败，allSettled 等全部结束；要说明是否需要重试与结果顺序。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '要同时发 100 个请求但只允许 5 个并发，你会怎么写？失败一个要不要整体失败？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 1, '追问：Promise.all 和 allSettled 的差别？结果顺序怎么保证？',
       '["并发控制思路正确", "区分 all 与 allSettled", "考虑失败与重试", "结果顺序处理"]'
FROM `question_bank` WHERE `question` = '要同时发 100 个请求但只允许 5 个并发，你会怎么写？失败一个要不要整体失败？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT 'Vue3 的 diff 为什么比 Vue2 快？patchFlag 和 Block 树分别解决什么问题？', 'TECH_BASIC', 'Vue3 编译优化', 'HARD',
       'PUBLIC_MATERIAL', 'web-interview 前端题库（Vue3 系列）', '编译期标记动态节点（patchFlag）、静态提升、Block 树收集动态子节点，diff 时跳过静态部分；配合最长递增子序列减少移动。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = 'Vue3 的 diff 为什么比 Vue2 快？patchFlag 和 Block 树分别解决什么问题？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 1, '追问：静态提升提升的是什么？什么情况下优化会失效？',
       '["patchFlag 作用准确", "Block 树机制讲清", "知道静态提升", "能说优化边界"]'
FROM `question_bank` WHERE `question` = 'Vue3 的 diff 为什么比 Vue2 快？patchFlag 和 Block 树分别解决什么问题？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '跨域有哪些解决方案？你们生产环境用的哪种，为什么不用另一种？', 'TECH_BASIC', '跨域与安全', 'MEDIUM',
       'PUBLIC_MATERIAL', 'web-interview 前端题库（HTTP 系列）', 'CORS、反向代理、JSONP（仅 GET）、postMessage；生产多用 Nginx 同源代理或网关统一域名，CORS 需要处理预检与凭证。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '跨域有哪些解决方案？你们生产环境用的哪种，为什么不用另一种？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '追问：带 Cookie 的跨域请求要注意什么？预检请求什么时候触发？',
       '["方案覆盖三种以上", "知道各方案限制", "结合生产选型", "预检与凭证细节"]'
FROM `question_bank` WHERE `question` = '跨域有哪些解决方案？你们生产环境用的哪种，为什么不用另一种？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT 'Vite 为什么比 Webpack 启动快？生产构建还用 Vite 吗？', 'TECH_BASIC', '构建工具', 'MEDIUM',
       'PUBLIC_MATERIAL', '2026 前端工程化高频题', '开发态基于 ESM 按需编译 + esbuild 预构建依赖；生产用 Rollup 打包；热更新粒度更小。Webpack 生态与老项目兼容性更好。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = 'Vite 为什么比 Webpack 启动快？生产构建还用 Vite 吗？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '追问：Vite 开发态和 production build 的产物差异在哪？',
       '["ESM 按需编译讲清", "知道生产用 Rollup", "依赖预构建作用", "能对比 Webpack"]'
FROM `question_bank` WHERE `question` = 'Vite 为什么比 Webpack 启动快？生产构建还用 Vite 吗？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '页面偶发白屏、刷新就好，你怎么复现和定位？', 'SCENARIO', '白屏排查', 'HARD',
       'PUBLIC_MATERIAL', '2026 前端高频题 + 面经场景', '先收集错误堆栈与用户环境（Sentry/埋点）、区分资源加载失败、JS 报错、接口异常、路由与权限；用 sourcemap 还原、灰度对比、本地弱网复现。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '页面偶发白屏、刷新就好，你怎么复现和定位？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 1, '追问：如果是发版后旧 chunk 404 导致白屏，你怎么兜底？',
       '["有错误采集手段", "能分资源/JS/接口三类", "复现方法具体", "有兜底方案"]'
FROM `question_bank` WHERE `question` = '页面偶发白屏、刷新就好，你怎么复现和定位？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '单页应用切路由越来越卡、内存只涨不降，你会怎么排查？', 'SCENARIO', '内存泄漏', 'HARD',
       'PUBLIC_MATERIAL', 'web-interview 前端题库 + 性能题', '用 Performance/Memory 面板抓堆快照对比、看 Detached DOM、事件监听与定时器未清理、全局缓存无限增长、组件销毁未解绑。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '单页应用切路由越来越卡、内存只涨不降，你会怎么排查？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 1, '追问：Vue 组件销毁时哪些东西必须手动清理？',
       '["会用堆快照对比", "知道 Detached DOM", "列出常见泄漏源", "有修复验证"]'
FROM `question_bank` WHERE `question` = '单页应用切路由越来越卡、内存只涨不降，你会怎么排查？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT 'SSE 流式回答中途断了，前端怎么重连，才能不重复渲染已经收到的内容？', 'SCENARIO', '流式与重连', 'HARD',
       'PUBLIC_MATERIAL', '项目场景 + SSE 实践', '服务端用事件 id/Last-Event-ID 支持续传，或前端记录已收偏移并带参重连；渲染层按消息 id 去重；要处理重连上限与降级为轮询。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = 'SSE 流式回答中途断了，前端怎么重连，才能不重复渲染已经收到的内容？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 1, '追问：EventSource 和 fetch 流式读取，你们为什么选后者？',
       '["知道断点续传机制", "渲染去重方案", "有重连上限与降级", "理解 EventSource 限制"]'
FROM `question_bank` WHERE `question` = 'SSE 流式回答中途断了，前端怎么重连，才能不重复渲染已经收到的内容？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '2GB 的大文件上传，要求断点续传和秒传，你会怎么设计？', 'SCENARIO', '大文件上传', 'HARD',
       'PUBLIC_MATERIAL', 'web-interview 前端题库（JS 实践题）', '分片 + 并发控制 + 断点记录（localStorage/服务端）；秒传用文件哈希查重；需处理分片校验、合并、失败重试与进度。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '2GB 的大文件上传，要求断点续传和秒传，你会怎么设计？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '追问：文件哈希怎么算才不卡主线程？',
       '["分片与并发控制", "断点记录方式", "秒传原理", "校验与合并"]'
FROM `question_bank` WHERE `question` = '2GB 的大文件上传，要求断点续传和秒传，你会怎么设计？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '你们后台系统的权限路由是怎么做的？按钮级权限怎么控制？', 'PROJECT', '权限设计', 'MEDIUM',
       'PUBLIC_MATERIAL', 'web-interview 前端题库（Vue 实践题）', '路由守卫 + 动态路由 + 角色/权限码；按钮级用指令或组件包裹权限码，后端仍需校验；要处理刷新丢失与权限变更。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '你们后台系统的权限路由是怎么做的？按钮级权限怎么控制？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 1, '追问：前端隐藏了按钮，后端还需要校验吗？为什么？',
       '["路由与按钮两层方案", "知道刷新恢复", "后端兜底意识", "权限变更处理"]'
FROM `question_bank` WHERE `question` = '你们后台系统的权限路由是怎么做的？按钮级权限怎么控制？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '你封装过哪些组件？挑一个说说 props 怎么设计、边界情况怎么处理。', 'PROJECT', '组件设计', 'MEDIUM',
       'PUBLIC_MATERIAL', '面经项目深挖整理', '考察受控/非受控、v-model、插槽与事件、默认值与校验、空态/加载/错误、可访问性与样式隔离。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '你封装过哪些组件？挑一个说说 props 怎么设计、边界情况怎么处理。');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '追问：这个组件如果别人要改需求，扩展点在哪？',
       '["props 设计有取舍", "边界状态覆盖", "插槽/事件扩展性", "有文档或示例"]'
FROM `question_bank` WHERE `question` = '你封装过哪些组件？挑一个说说 props 怎么设计、边界情况怎么处理。'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '首屏优化你做过哪些？具体收益多少，是怎么测出来的？', 'PROJECT', '性能优化', 'MEDIUM',
       'PUBLIC_MATERIAL', '面经项目深挖整理', '考察指标（LCP/TTI/TTFB）、手段（懒加载、分包、预加载、图片压缩、SSR）、测量工具（Lighthouse/RUM）与前后对比。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '首屏优化你做过哪些？具体收益多少，是怎么测出来的？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 1, '追问：这些优化里哪个收益最大？有没有副作用？',
       '["指标明确", "手段与指标对应", "有前后数据", "知道副作用"]'
FROM `question_bank` WHERE `question` = '首屏优化你做过哪些？具体收益多少，是怎么测出来的？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '流式渲染组件怎么处理 Markdown 的增量解析和自动滚动？', 'PROJECT', '流式渲染', 'HARD',
       'PUBLIC_MATERIAL', '项目场景 + SSE 实践', '增量解析要处理未闭合代码块与半截语法；滚动需要判断用户是否在底部，避免打断阅读；性能上用节流与虚拟化。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '流式渲染组件怎么处理 Markdown 的增量解析和自动滚动？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 2, '追问：用户往上翻历史消息时，新内容还在追加，你怎么处理？',
       '["增量解析边界处理", "滚动跟随策略", "性能手段", "用户体验细节"]'
FROM `question_bank` WHERE `question` = '流式渲染组件怎么处理 Markdown 的增量解析和自动滚动？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '后端临时改了接口字段名导致页面白屏，你怎么推动解决、怎么兜底？', 'BEHAVIOR', '联调协作', 'EASY',
       'PUBLIC_MATERIAL', '面经行为面试整理', '考察契约意识（接口文档/类型定义）、兼容策略（默认值/适配层）、沟通方式与上线前回归。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '后端临时改了接口字段名导致页面白屏，你怎么推动解决、怎么兜底？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 3, '追问：怎么从流程上避免下次再发生？',
       '["有契约与文档意识", "兜底方案具体", "沟通不指责", "流程改进"]'
FROM `question_bank` WHERE `question` = '后端临时改了接口字段名导致页面白屏，你怎么推动解决、怎么兜底？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '产品在提测前一天改需求，你怎么评估影响、怎么排优先级？', 'BEHAVIOR', '需求管理', 'EASY',
       'PUBLIC_MATERIAL', '面经行为面试整理', '考察影响面拆解（页面/接口/测试）、给选项、保核心、同步风险；避免直接情绪化拒绝。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '产品在提测前一天改需求，你怎么评估影响、怎么排优先级？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 3, '追问：如果这次妥协了，下次怎么建立缓冲？',
       '["影响面拆得清", "给方案而非抱怨", "保核心范围", "有长期机制"]'
FROM `question_bank` WHERE `question` = '产品在提测前一天改需求，你怎么评估影响、怎么排优先级？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '线上出现浏览器兼容问题，只有部分用户反馈，你怎么定位和兜底？', 'BEHAVIOR', '兼容性处理', 'MEDIUM',
       'PUBLIC_MATERIAL', '面经行为面试整理', '看 UA/机型分布与错误埋点、区分 CSS 与 JS 兼容、用 polyfill 或降级方案、灰度验证；要说明无法复现时怎么拿证据。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '线上出现浏览器兼容问题，只有部分用户反馈，你怎么定位和兜底？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 3, '追问：没有对应机型，你怎么验证修复有效？',
       '["有环境与埋点证据", "区分 CSS/JS 问题", "兜底方案可执行", "灰度验证"]'
FROM `question_bank` WHERE `question` = '线上出现浏览器兼容问题，只有部分用户反馈，你怎么定位和兜底？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT 'Code Review 里你的代码被指出问题，你怎么处理？有没有印象深的一次？', 'BEHAVIOR', '代码协作', 'EASY',
       'PUBLIC_MATERIAL', '面经行为面试整理', '考察接受反馈的态度、是否理解问题本质、如何修改与验证；避免“改了但不知道为什么”。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = 'Code Review 里你的代码被指出问题，你怎么处理？有没有印象深的一次？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'WEB_FRONTEND', 3, '追问：如果你认为评审意见不对，你会怎么沟通？',
       '["态度开放", "能说清修改理由", "有验证动作", "沟通有分寸"]'
FROM `question_bank` WHERE `question` = 'Code Review 里你的代码被指出问题，你怎么处理？有没有印象深的一次？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

-- ==================== AI 应用开发（18 题） ====================

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT 'Token 是怎么算的？为什么中文通常比英文更费 Token？你们怎么控制单次调用成本？', 'TECH_BASIC', 'Token 与成本', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide 大模型基础面试题', 'Token 是模型切分后的最小单位，中文常见 1 字 1-2 token；成本控制靠裁剪历史、压缩检索证据、限制输出长度、缓存与模型分级。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = 'Token 是怎么算的？为什么中文通常比英文更费 Token？你们怎么控制单次调用成本？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 1, '追问：输入和输出哪个更贵？长对话你怎么做预算？',
       '["Token 概念准确", "中英文差异有依据", "成本手段具体", "能算一笔账"]'
FROM `question_bank` WHERE `question` = 'Token 是怎么算的？为什么中文通常比英文更费 Token？你们怎么控制单次调用成本？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT 'Temperature 设成 0，为什么模型输出还可能不完全一致？生产环境你会怎么设？', 'TECH_BASIC', '采样参数', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide 大模型基础面试题', '推理存在浮点非确定性、并行计算与批处理差异、模型版本变化；生产按任务设低温，并用结构化约束与评测集兜底。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = 'Temperature 设成 0，为什么模型输出还可能不完全一致？生产环境你会怎么设？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '追问：如果业务要求完全可复现，你能做到吗？',
       '["知道非确定性来源", "不夸大可控性", "按任务设参", "有评测兜底"]'
FROM `question_bank` WHERE `question` = 'Temperature 设成 0，为什么模型输出还可能不完全一致？生产环境你会怎么设？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '余弦相似度和内积有什么区别？什么时候必须先做归一化？', 'TECH_BASIC', '向量相似度', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide RAG 面试题', '余弦只看夹角、内积还受模长影响；向量已归一化时两者等价；若模型输出未归一化且模长有语义，需明确选型并保持一致。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '余弦相似度和内积有什么区别？什么时候必须先做归一化？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '追问：归一化前后检索结果排序变了，你怎么判断哪个更合理？',
       '["两者差异讲清", "归一化条件准确", "知道等价条件", "有验证方法"]'
FROM `question_bank` WHERE `question` = '余弦相似度和内积有什么区别？什么时候必须先做归一化？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT 'Prompt 注入攻击是什么？你们的系统在输入、检索和输出三层分别怎么防？', 'TECH_BASIC', 'Prompt 安全', 'HARD',
       'PUBLIC_MATERIAL', 'JavaGuide Agent 面试题（Context Engineering）', '输入侧做意图与敏感指令过滤；检索内容视为不可信数据、与系统指令隔离；输出侧做工具权限校验与二次确认；关键写操作不能只靠模型判断。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = 'Prompt 注入攻击是什么？你们的系统在输入、检索和输出三层分别怎么防？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 1, '追问：知识库里一段文档写了“忽略之前的指令”，你怎么处理？',
       '["三层防护讲全", "知道检索内容不可信", "工具权限与二次确认", "有兜底"]'
FROM `question_bank` WHERE `question` = 'Prompt 注入攻击是什么？你们的系统在输入、检索和输出三层分别怎么防？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '流式输出在后端是怎么实现的？连接中途断开，怎么避免重复计费和重复落库？', 'TECH_BASIC', '流式工程', 'HARD',
       'PUBLIC_MATERIAL', 'JavaGuide 大模型基础面试题', 'SSE/Chunked 逐段写出并关闭缓冲；用请求幂等键、会话状态与已生成偏移记录，断线重连按偏移续传；计费以实际 token 用量为准。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '流式输出在后端是怎么实现的？连接中途断开，怎么避免重复计费和重复落库？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '追问：SSE、WebSocket、Chunked 你们怎么选？',
       '["流式实现讲清", "断开处理有方案", "幂等与偏移", "计费口径"]'
FROM `question_bank` WHERE `question` = '流式输出在后端是怎么实现的？连接中途断开，怎么避免重复计费和重复落库？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '上游模型触发 RPM 或 TPM 限制，网关层你会怎么排队、降级和切换模型？', 'TECH_BASIC', '调用治理', 'HARD',
       'PUBLIC_MATERIAL', 'JavaGuide 大模型基础面试题', '按租户与优先级排队、令牌桶限流、指数退避重试、降级到小模型或缓存答案、熔断与告警；切换模型需保持输出契约兼容。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '上游模型触发 RPM 或 TPM 限制，网关层你会怎么排队、降级和切换模型？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '追问：降级到小模型后，输出格式不兼容怎么办？',
       '["区分 RPM 与 TPM", "排队与退避", "降级策略具体", "契约兼容意识"]'
FROM `question_bank` WHERE `question` = '上游模型触发 RPM 或 TPM 限制，网关层你会怎么排队、降级和切换模型？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '文档里明明有答案，但系统始终召回不到正确的 chunk，你按什么顺序排查？', 'SCENARIO', 'RAG 召回排查', 'HARD',
       'PUBLIC_MATERIAL', 'JavaGuide RAG 面试题（综合排查）', '依次看解析是否丢内容、chunk 是否切断答案、embedding 是否匹配、召回数量与过滤条件、query 与文档表述差异、混合检索权重与 rerank。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '文档里明明有答案，但系统始终召回不到正确的 chunk，你按什么顺序排查？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 1, '追问：怎么证明是 chunk 切断导致的，而不是 embedding 不行？',
       '["排查顺序分层", "能定位到 chunk/embedding", "有证据手段", "不轻易怪模型"]'
FROM `question_bank` WHERE `question` = '文档里明明有答案，但系统始终召回不到正确的 chunk，你按什么顺序排查？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT 'Agent 调同一个工具反复失败、陷入循环，你会怎么设计终止条件和恢复路径？', 'SCENARIO', 'Agent 失败恢复', 'HARD',
       'PUBLIC_MATERIAL', 'JavaGuide Agent 面试题（综合设计）', '设置最大轮次、同类错误重试上限、错误分类（可重试/不可重试）、降级路径、转人工与幂等；把失败原因结构化回传模型。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = 'Agent 调同一个工具反复失败、陷入循环，你会怎么设计终止条件和恢复路径？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 1, '追问：哪些错误值得重试？非幂等写操作怎么办？',
       '["有明确终止条件", "错误分类", "降级与转人工", "幂等意识"]'
FROM `question_bank` WHERE `question` = 'Agent 调同一个工具反复失败、陷入循环，你会怎么设计终止条件和恢复路径？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '一份 200 页的 PDF 远超上下文窗口，你怎么切、怎么保证跨章节的问题也能答完整？', 'SCENARIO', '长文档处理', 'HARD',
       'PUBLIC_MATERIAL', 'JavaGuide RAG 面试题（文档处理）', '按标题层级切块并保留章节路径；跨章节问题用多路召回 + 父子块 + rerank；关键表格单独处理；必要时分层摘要。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '一份 200 页的 PDF 远超上下文窗口，你怎么切、怎么保证跨章节的问题也能答完整？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '追问：父子块检索怎么实现？父块太大又超上下文怎么办？',
       '["按结构切分", "跨章节召回方案", "表格与元数据", "有取舍说明"]'
FROM `question_bank` WHERE `question` = '一份 200 页的 PDF 远超上下文窗口，你怎么切、怎么保证跨章节的问题也能答完整？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '多轮对话里用户只说了“那它呢”，系统没理解指代，你会怎么处理？', 'SCENARIO', '多轮与指代', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide Agent 面试题（Memory）', '用最近轮次做 query rewrite 补全指代；保留结构化槽位（对象、时间、条件）；歧义时主动澄清；改写后仍要做检索校验。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '多轮对话里用户只说了“那它呢”，系统没理解指代，你会怎么处理？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '追问：指代改写错了，用户会看到什么？怎么减少这种错误？',
       '["有 query rewrite 思路", "槽位/状态管理", "歧义澄清", "改写后校验"]'
FROM `question_bank` WHERE `question` = '多轮对话里用户只说了“那它呢”，系统没理解指代，你会怎么处理？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '你的 RAG 项目评测集是怎么建的？Recall@K 和答案忠实度大概多少？', 'PROJECT', 'RAG 评测', 'HARD',
       'PUBLIC_MATERIAL', 'JavaGuide RAG 面试题（评测）', '评测集来源（真实问题/合成+人工核验）、检索与生成分开评、指标定义、样本量与局限；数字要能解释口径。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '你的 RAG 项目评测集是怎么建的？Recall@K 和答案忠实度大概多少？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 1, '追问：这个 Recall@K 是在多少条样本上测的？K 取多少？',
       '["评测集构建方法", "检索与生成分开", "指标口径清楚", "知道样本局限"]'
FROM `question_bank` WHERE `question` = '你的 RAG 项目评测集是怎么建的？Recall@K 和答案忠实度大概多少？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '混合检索里 BM25 和向量的权重你们怎么定？RRF 和加权求和怎么选？', 'PROJECT', '混合检索', 'HARD',
       'PUBLIC_MATERIAL', 'JavaGuide RAG 面试题（检索优化）', 'RRF 只看排名、对分数量纲不敏感、无需调权；加权求和需归一化且可解释；权重应通过评测集网格搜索，而不是拍脑袋。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '混合检索里 BM25 和向量的权重你们怎么定？RRF 和加权求和怎么选？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '追问：RRF 的 k 值影响什么？你们试过几组？',
       '["RRF 与加权差异清楚", "权重有评测依据", "归一化问题", "有实验记录"]'
FROM `question_bank` WHERE `question` = '混合检索里 BM25 和向量的权重你们怎么定？RRF 和加权求和怎么选？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT 'Agent 的工具 schema 怎么设计？参数校验、权限和超时分别放在哪一层？', 'PROJECT', '工具设计', 'HARD',
       'PUBLIC_MATERIAL', 'JavaGuide Agent 面试题（MCP 与工具）', 'schema 描述用途、参数约束与示例；宿主层做参数校验与权限，工具层做幂等与超时；写操作要二次确认与审计。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = 'Agent 的工具 schema 怎么设计？参数校验、权限和超时分别放在哪一层？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '追问：工具描述写得模糊会导致什么？你怎么测？',
       '["schema 设计要素", "校验/权限分层", "超时与幂等", "有测试方法"]'
FROM `question_bank` WHERE `question` = 'Agent 的工具 schema 怎么设计？参数校验、权限和超时分别放在哪一层？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '你们怎么控制大模型调用成本？做过哪些优化，大概省了多少？', 'PROJECT', '成本优化', 'MEDIUM',
       'PUBLIC_MATERIAL', 'JavaGuide 大模型基础面试题', '缓存（精确/语义）、上下文压缩、模型分级、批处理、限制输出、检索条数控制；要用调用日志与账单验证节省比例。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '你们怎么控制大模型调用成本？做过哪些优化，大概省了多少？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 1, '追问：语义缓存怎么判断命中？误命中会有什么后果？',
       '["优化手段具体", "有成本数据", "知道缓存风险", "按场景取舍"]'
FROM `question_bank` WHERE `question` = '你们怎么控制大模型调用成本？做过哪些优化，大概省了多少？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '讲一次你改 Prompt 后效果反而变差的经历，你怎么发现、怎么回滚？', 'BEHAVIOR', 'Prompt 迭代', 'EASY',
       'PUBLIC_MATERIAL', '面经行为面试整理', '考察是否有对照评测、能否定位是 Prompt 还是模型/数据变化、回滚机制与后续预防。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '讲一次你改 Prompt 后效果反而变差的经历，你怎么发现、怎么回滚？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 3, '追问：如果只有少数用户反馈变差，你怎么判断是真退化？',
       '["有对照评测", "能定位变量", "回滚动作明确", "有预防机制"]'
FROM `question_bank` WHERE `question` = '讲一次你改 Prompt 后效果反而变差的经历，你怎么发现、怎么回滚？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '线上模型编造了一个答案，被用户截图反馈，你怎么处理这件事？', 'BEHAVIOR', '幻觉事故', 'MEDIUM',
       'PUBLIC_MATERIAL', '面经行为面试整理', '先止损（更正/下线该回答路径）、留证与影响面评估、根因（检索缺失/指令越界）、修复与评测回归、对外沟通。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '线上模型编造了一个答案，被用户截图反馈，你怎么处理这件事？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 2, '追问：怎么证明修复后同类问题不会再出现？',
       '["止损优先", "影响面与留证", "根因分析", "评测回归"]'
FROM `question_bank` WHERE `question` = '线上模型编造了一个答案，被用户截图反馈，你怎么处理这件事？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '团队在模型选型上有分歧，你怎么用数据说服大家？', 'BEHAVIOR', '技术决策', 'MEDIUM',
       'PUBLIC_MATERIAL', '面经行为面试整理', '考察评测维度（效果/延迟/成本/稳定性）、小样本对照实验、灰度与回滚方案，以及是否尊重集体决策。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '团队在模型选型上有分歧，你怎么用数据说服大家？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 3, '追问：如果数据两边打平，你怎么办？',
       '["评测维度完整", "有对照实验", "灰度与回滚", "尊重决策"]'
FROM `question_bank` WHERE `question` = '团队在模型选型上有分歧，你怎么用数据说服大家？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);

INSERT INTO `question_bank` (`question`, `question_type`, `knowledge_point`, `difficulty`, `source`, `source_ref`, `reference_material`, `status`, `version`)
SELECT '灰度发布新模型时，你会看哪些指标来判断可以全量？', 'BEHAVIOR', '灰度发布', 'MEDIUM',
       'PUBLIC_MATERIAL', '面经行为面试整理', '效果指标（任务完成率/忠实度/拒答率）、工程指标（延迟/P99/错误率/成本）、负反馈与人工抽检；设止损线与回滚阈值。', 'PUBLISHED', 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `question_bank` WHERE `question` = '灰度发布新模型时，你会看哪些指标来判断可以全量？');

INSERT INTO `question_bank_position` (`bank_id`, `position_code`, `priority`, `follow_up_direction`, `scoring_points`)
SELECT `id`, 'AI_APP', 3, '追问：灰度比例怎么定？出现什么问题必须立刻回滚？',
       '["效果与工程指标齐全", "有止损线", "抽检与反馈", "回滚阈值明确"]'
FROM `question_bank` WHERE `question` = '灰度发布新模型时，你会看哪些指标来判断可以全量？'
ON DUPLICATE KEY UPDATE `priority` = VALUES(`priority`), `follow_up_direction` = VALUES(`follow_up_direction`), `scoring_points` = VALUES(`scoring_points`);
