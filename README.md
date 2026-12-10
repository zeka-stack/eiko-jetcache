# Eiko 公共字典共享缓存

`eiko-dict-redis-spring-boot-starter` 为 Zeka 字典服务提供 Redis 适配。多个实例读同一个公共字典库时，数据库提交后通过同一个缓存键失效，下一次读取从 MySQL 加载。字典事务内的查询直接读库。

消费工程已有 Servlet SSM 和字典数据源时，引入 `dev.dong4j:eiko-dict-redis-spring-boot-starter`，配置 `spring.data.redis`、`zeka-stack.dict.cache-type=redis` 以及共享的应用名或 `zeka-stack.dict.redis.namespace`。键格式为 `zeka:dict:public:<namespace>:<typeCode>`，有效期取 `cache-expire-time`（秒）。公共类型及其值的归属为 `0/default` 或两个字段均为 NULL。

断连期间查询回源 MySQL，主动刷新返回失败。期间已经提交的写入需在恢复后授权刷新，或等旧键自然过期。单实例可直接使用 Cubo 字典 starter 选择 memory 或 none。
