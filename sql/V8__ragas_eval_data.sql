-- ====================================================
-- V8: RAGAS 四维评估种子数据
-- 15 条知识笔记 + 16 条标注 query（3 个评估分组）
-- ====================================================

USE interview_ai;

-- ====================================================
-- Step 1: 知识笔记（15条，逐条插入以捕获自增ID）
-- ====================================================

INSERT INTO knowledge_entry (user_id, title, content, category, tags, is_public)
VALUES (1, 'Java volatile 关键字原理',
        '# volatile 关键字\n\nvolatile 是 Java 虚拟机提供的轻量级同步机制。\n\n'
        '## 三大特性\n'
        '1. **可见性**：对一个 volatile 变量的写，总是 happens-before 后续对它的读\n'
        '2. **禁止指令重排序**：通过内存屏障阻止 JVM 和 CPU 对 volatile 变量读写重排序\n'
        '3. **不保证原子性**：volatile 无法保证复合操作（如 i++）的原子性\n\n'
        '## 底层实现\n'
        '- lock 前缀指令\n'
        '- 写操作后执行 StoreLoad 屏障\n'
        '- x86 架构下 volatile 写 = 普通写 + StoreLoad 屏障\n\n'
        '## 典型应用\n'
        '- 单例 double-checked locking\n'
        '- 状态标记位',
        'INTERVIEW_NOTE', 'Java,volatile,JMM,内存屏障', 0);
SET @v1 = LAST_INSERT_ID();

INSERT INTO knowledge_entry (user_id, title, content, category, tags, is_public)
VALUES (1, 'Java 内存模型 JMM 详解',
        '# Java 内存模型\n\n'
        '## 核心概念\n'
        '- **主内存**：所有线程共享，存储所有变量\n'
        '- **工作内存**：每个线程私有，存储主内存变量副本\n'
        '- 线程只能操作工作内存，不能直接操作主内存\n\n'
        '## happens-before 规则\n'
        '1. 程序顺序规则\n'
        '2. volatile 变量规则：volatile 写 happens-before 后续 volatile 读\n'
        '3. 锁规则：unlock happens-before 后续 lock\n'
        '4. 传递性\n\n'
        '## 内存屏障\n'
        'LoadLoad、StoreStore、LoadStore、StoreLoad 四种',
        'INTERVIEW_NOTE', 'Java,JMM,happens-before,内存屏障', 0);
SET @v2 = LAST_INSERT_ID();

INSERT INTO knowledge_entry (user_id, title, content, category, tags, is_public)
VALUES (1, 'synchronized 锁升级机制',
        '# synchronized 锁升级\n\n'
        'JDK 1.6 后 synchronized 不再是重量级锁，逐步升级：\n\n'
        '## 四种状态\n'
        '1. **无锁**\n'
        '2. **偏向锁**：锁总是被同一线程获取\n'
        '3. **轻量级锁**：CAS 自旋获取\n'
        '4. **重量级锁**：向 OS 申请 mutex，线程阻塞\n\n'
        '## 升级路径（单向不可逆）\n'
        '无锁 → 偏向锁 → 轻量级锁 → 重量级锁\n\n'
        '## 锁消除与锁粗化\n'
        '- JIT 会优化不必要的同步\n'
        '- 连续加锁会合并为更大范围的锁',
        'INTERVIEW_NOTE', 'Java,synchronized,锁升级,CAS', 0);
SET @v3 = LAST_INSERT_ID();

INSERT INTO knowledge_entry (user_id, title, content, category, tags, is_public)
VALUES (1, 'ConcurrentHashMap 源码分析',
        '# ConcurrentHashMap\n\n'
        '线程安全的 HashMap，JDK 1.8 用 CAS + synchronized。\n\n'
        '## JDK 1.7 vs 1.8\n'
        '- 1.7：Segment 分段锁，默认 16 段\n'
        '- 1.8：CAS + synchronized 锁单个桶，并发度更高\n\n'
        '## 核心方法\n'
        '- **put()**：先 CAS，失败则 synchronized 锁桶头节点\n'
        '- **get()**：无锁，Node.val 和 Node.next 都是 volatile\n'
        '- **size()**：LongAdder 累加，不锁整个表',
        'INTERVIEW_NOTE', 'Java,ConcurrentHashMap,CAS,线程安全', 0);
SET @v4 = LAST_INSERT_ID();

INSERT INTO knowledge_entry (user_id, title, content, category, tags, is_public)
VALUES (1, 'Redis 缓存穿透与雪崩解决方案',
        '# 缓存三大问题\n\n'
        '## 1. 缓存穿透\n'
        '查询不存在的数据，请求穿过缓存直达 DB。\n'
        '**解决**：布隆过滤器 + 缓存空值（短 TTL）\n\n'
        '## 2. 缓存击穿\n'
        '热点 key 过期瞬间，大量请求打到 DB。\n'
        '**解决**：互斥锁让一个线程重建缓存 + 逻辑过期\n\n'
        '## 3. 缓存雪崩\n'
        '大量 key 同时过期或 Redis 宕机。\n'
        '**解决**：过期时间加随机值 + 主从哨兵 + 多级缓存 + 限流降级',
        'INTERVIEW_NOTE', 'Redis,缓存穿透,布隆过滤器,缓存雪崩', 0);
SET @v5 = LAST_INSERT_ID();

INSERT INTO knowledge_entry (user_id, title, content, category, tags, is_public)
VALUES (1, 'Redis 分布式锁实现',
        '# Redis 分布式锁\n\n'
        '## 基本实现\n'
        '`SET lock_key unique_value NX EX 30`\n\n'
        '## 关键问题\n'
        '1. **锁释放**：Lua 脚本保证判断+删除原子性\n'
        '2. **锁续期**：Redisson Watch Dog 自动续期，默认每 10s 续到 30s\n'
        '3. **主从切换**：主节点宕机锁丢失 → RedLock 算法\n\n'
        '## 与 Zookeeper 对比\n'
        '- Redis：AP，性能高\n'
        '- ZK：CP，一致性更强',
        'INTERVIEW_NOTE', 'Redis,分布式锁,Redisson,SETNX', 0);
SET @v6 = LAST_INSERT_ID();

INSERT INTO knowledge_entry (user_id, title, content, category, tags, is_public)
VALUES (1, 'MySQL B+树索引原理',
        '# B+ 树索引\n\n'
        'InnoDB 默认使用 B+ 树作为索引结构。\n\n'
        '## B+ 树特点\n'
        '- 所有数据存在叶子节点，非叶子只存 key\n'
        '- 叶子节点间用双向链表连接，范围查询快\n'
        '- 每个节点 = 16KB（InnoDB 页大小）\n\n'
        '## 聚集索引 vs 辅助索引\n'
        '- **聚集索引**：叶子存整行数据（主键索引）\n'
        '- **辅助索引**：叶子存主键值，需要回表\n\n'
        '## 最左前缀原则\n'
        '联合索引 (a,b,c)：查询必须包含 a 才能用索引',
        'INTERVIEW_NOTE', 'MySQL,B+树,索引,聚集索引', 0);
SET @v7 = LAST_INSERT_ID();

INSERT INTO knowledge_entry (user_id, title, content, category, tags, is_public)
VALUES (1, 'MySQL 慢查询分析与优化',
        '# 慢查询优化\n\n'
        '## 定位\n'
        '- `slow_query_log` 开启慢查询日志\n'
        '- `long_query_time` 设置阈值（建议 1s）\n'
        '- `EXPLAIN` 分析执行计划\n\n'
        '## EXPLAIN 关键字段\n'
        '- **type**：ALL < index < range < ref < eq_ref < const，至少到 range\n'
        '- **key**：实际使用的索引\n'
        '- **Extra**：Using filesort 要优化，Using index 是覆盖索引\n\n'
        '## 优化策略\n'
        '1. 避免 SELECT *\n'
        '2. 覆盖索引避免回表\n'
        '3. 大表分页用游标而非 OFFSET\n'
        '4. WHERE 中不对列做函数运算',
        'INTERVIEW_NOTE', 'MySQL,慢查询,EXPLAIN,索引优化', 0);
SET @v8 = LAST_INSERT_ID();

INSERT INTO knowledge_entry (user_id, title, content, category, tags, is_public)
VALUES (1, 'Spring IOC 控制反转原理',
        '# Spring IOC\n\n'
        '## 核心概念\n'
        'IoC 将对象创建和依赖管理的控制权从应用代码转移到 Spring 容器。\n\n'
        '## 容器接口\n'
        '- **BeanFactory**：基础容器，延迟加载\n'
        '- **ApplicationContext**：高级容器，启动时预初始化单例 Bean\n\n'
        '## Bean 生命周期\n'
        '实例化 → 属性赋值 → Aware 回调 → BeanPostProcessor 前置 → '
        'init-method → BeanPostProcessor 后置 → 使用 → destroy\n\n'
        '## 依赖注入方式\n'
        '- 构造器注入：推荐，便于测试\n'
        '- Setter 注入：可选依赖\n'
        '- @Autowired 字段注入：最方便但不利于单测',
        'INTERVIEW_NOTE', 'Spring,IOC,Bean,依赖注入', 0);
SET @v9 = LAST_INSERT_ID();

INSERT INTO knowledge_entry (user_id, title, content, category, tags, is_public)
VALUES (1, 'Spring AOP 实现与代理模式',
        '# AOP 面向切面编程\n\n'
        '## 核心概念\n'
        '- Aspect 切面、Join Point 连接点、Advice 通知\n'
        '- Before / After / Around / AfterReturning / AfterThrowing\n\n'
        '## 两种代理\n'
        '- **JDK 动态代理**：基于接口，Proxy.newProxyInstance()\n'
        '- **CGLIB 代理**：继承 + 字节码生成子类\n'
        '- Spring 默认：有接口用 JDK，无接口用 CGLIB\n\n'
        '## 应用场景\n'
        '- 事务管理 @Transactional\n'
        '- 日志、权限校验\n'
        '- 自定义注解（如 @RateLimit）',
        'INTERVIEW_NOTE', 'Spring,AOP,代理,CGLIB', 0);
SET @v10 = LAST_INSERT_ID();

INSERT INTO knowledge_entry (user_id, title, content, category, tags, is_public)
VALUES (1, 'JVM 垃圾回收 GC 算法',
        '# JVM 垃圾回收\n\n'
        '## 判断存活\n'
        '- 引用计数法：无法解决循环引用\n'
        '- **可达性分析**：从 GC Roots 出发，不可达的可回收\n\n'
        '## GC 算法\n'
        '1. 标记-清除：有碎片\n'
        '2. 标记-整理：适合老年代\n'
        '3. 复制算法：适合新生代\n'
        '4. 分代收集：新生代（复制）+ 老年代（标记-整理）\n\n'
        '## 收集器\n'
        '- Serial / ParNew / Parallel Scavenge（新生代）\n'
        '- CMS / G1 / ZGC（老年代/全堆）\n'
        '- G1 将堆分为多个 Region，优先回收垃圾最多的区域',
        'INTERVIEW_NOTE', 'JVM,GC,垃圾回收,G1', 0);
SET @v11 = LAST_INSERT_ID();

INSERT INTO knowledge_entry (user_id, title, content, category, tags, is_public)
VALUES (1, 'JVM 类加载机制与双亲委派',
        '# 类加载机制\n\n'
        '## 类加载过程\n'
        '加载 → 连接（验证+准备+解析）→ 初始化 → 使用 → 卸载\n\n'
        '## 三个类加载器\n'
        '- Bootstrap ClassLoader：加载 rt.jar（C++ 实现）\n'
        '- Extension ClassLoader：加载 ext 目录\n'
        '- Application ClassLoader：加载 classpath\n\n'
        '## 双亲委派\n'
        '加载请求先委托父加载器，父加载不了才自己加载。\n'
        '优点：避免 Class 重复加载 + 防止核心 API 被篡改\n\n'
        '## 打破双亲委派的场景\n'
        '- Tomcat：每个 WebApp 独立 WebappClassLoader\n'
        '- SPI：JDBC 驱动用线程上下文类加载器',
        'INTERVIEW_NOTE', 'JVM,类加载,双亲委派,ClassLoader', 0);
SET @v12 = LAST_INSERT_ID();

INSERT INTO knowledge_entry (user_id, title, content, category, tags, is_public)
VALUES (1, 'Java 线程池原理与参数',
        '# ThreadPoolExecutor\n\n'
        '## 七个核心参数\n'
        '- corePoolSize、maximumPoolSize、keepAliveTime\n'
        '- workQueue、threadFactory、handler\n\n'
        '## 任务执行流程\n'
        '1. 线程 < corePoolSize → 创建新线程\n'
        '2. 队列未满 → 入队\n'
        '3. 线程 < maximumPoolSize → 创建新线程\n'
        '4. 否则 → 拒绝策略\n\n'
        '## 四种拒绝策略\n'
        '- AbortPolicy：抛异常（默认）\n'
        '- CallerRunsPolicy：调用者线程执行\n'
        '- DiscardPolicy / DiscardOldestPolicy',
        'INTERVIEW_NOTE', 'Java,线程池,ThreadPoolExecutor,并发', 0);
SET @v13 = LAST_INSERT_ID();

INSERT INTO knowledge_entry (user_id, title, content, category, tags, is_public)
VALUES (1, 'HashMap 源码与演进',
        '# HashMap\n\n'
        '## 数据结构\n'
        '数组 + 链表 + 红黑树（JDK 1.8），默认容量 16，负载因子 0.75\n\n'
        '## put 过程\n'
        'hashCode 取模 → 定位桶 → 链表/红黑树插入\n'
        '- JDK 1.7：头插法，并发扩容可能死循环\n'
        '- JDK 1.8：尾插法，解决死循环\n\n'
        '## 扩容\n'
        '容量 ×2 → 重新 hash。1.8 优化：扩容后在原位置或原位置+旧容量\n\n'
        '## 线程安全替代\n'
        'ConcurrentHashMap',
        'INTERVIEW_NOTE', 'Java,HashMap,源码,扩容', 0);
SET @v14 = LAST_INSERT_ID();

INSERT INTO knowledge_entry (user_id, title, content, category, tags, is_public)
VALUES (1, '消息队列可靠性保证',
        '# MQ 消息可靠投递\n\n'
        '## 消息丢失三个阶段\n'
        '1. 生产者→Broker：confirm/事务模式\n'
        '2. Broker 内部：同步刷盘 + 主从复制\n'
        '3. Broker→消费者：手动 ACK\n\n'
        '## RabbitMQ vs Kafka\n'
        '- RabbitMQ：Exchange+Queue 灵活路由，适合业务调用\n'
        '- Kafka：顺序写磁盘 + 零拷贝，适合日志流处理\n\n'
        '## 幂等性\n'
        '数据库唯一索引或 Redis SETNX 去重，防止重复消费',
        'INTERVIEW_NOTE', 'MQ,RabbitMQ,Kafka,幂等', 0);
SET @v15 = LAST_INSERT_ID();


-- ====================================================
-- Step 2: 标注数据集（3 组 × 16 条）
-- 列名：user_id, eval_group, query, relevant_ids (JSON)
-- ====================================================

-- baseline: 语义相近但关键词不同 → 表征向量召回能力
INSERT INTO search_eval (user_id, eval_group, query, relevant_ids) VALUES
(1, 'baseline', 'Java 内存可见性', CAST(JSON_ARRAY(@v1) AS JSON)),
(1, 'baseline', '缓存高并发问题', JSON_ARRAY(@v5, @v6)),
(1, 'baseline', '数据库索引原理', JSON_ARRAY(@v7, @v8)),
(1, 'baseline', 'Spring 底层原理', JSON_ARRAY(@v9, @v10)),
(1, 'baseline', 'JVM 内存管理',   JSON_ARRAY(@v2, @v11, @v12)),
(1, 'baseline', '多线程安全实现', JSON_ARRAY(@v1, @v3, @v4, @v13)),
(1, 'baseline', 'Java 集合底层',  JSON_ARRAY(@v4, @v14)),
(1, 'baseline', '分布式一致性',    JSON_ARRAY(@v1, @v6, @v15)),
(1, 'baseline', '数据库性能调优', JSON_ARRAY(@v7, @v8)),
(1, 'baseline', 'Java 并发编程',  JSON_ARRAY(@v1, @v3, @v4, @v13, @v14));

-- hard-semantic: 关键词零重叠，纯靠语义匹配
INSERT INTO search_eval (user_id, eval_group, query, relevant_ids) VALUES
(1, 'hard-semantic', '共享变量线程间通信', JSON_ARRAY(@v1, @v2)),
(1, 'hard-semantic', '数据库加速技术',     JSON_ARRAY(@v7, @v8)),
(1, 'hard-semantic', '对象生命周期托管',    JSON_ARRAY(@v9, @v11));

-- mixed: 半语义半关键词重叠
INSERT INTO search_eval (user_id, eval_group, query, relevant_ids) VALUES
(1, 'mixed', 'synchronized和volatile区别', JSON_ARRAY(@v1, @v3)),
(1, 'mixed', 'Redis缓存雪崩解决方案',      JSON_ARRAY(@v5)),
(1, 'mixed', 'MySQL索引B+树',             JSON_ARRAY(@v7));
