---
name: eiko-dict-redis-spring-boot-starter
description: 在多个 Zeka Servlet 实例之间共享 MySQL 公共字典选项，配置 Redis 命名空间、过期时间和断连后的刷新。
license: MIT
---

# Redis 公共字典

选择 `dev.dong4j:eiko-dict-redis-spring-boot-starter`，版本由 Zeka 的 Cubo BOM 管理。该制品自带 Dict 和 Spring Data Redis。仅使用进程内缓存或关闭缓存时，选择 `dev.dong4j:cubo-dict-spring-boot-starter`。

```yaml
spring:
  application:
    name: order-service
  data:
    redis:
      host: ${REDIS_HOST}
      port: ${REDIS_PORT:6379}
      connect-timeout: 1s
      timeout: 1s
zeka-stack:
  dict:
    cache-type: redis
    cache-expire-time: 3600
    preload-cache: false
    redis:
      namespace: order-prod
```

使用相同 MySQL 字典表的实例共享 Redis 和命名空间。独立数据库或环境应使用不同命名空间，允许字母、数字、点、横线、下划线，省略时使用 spring.application.name。TTL 单位为秒，须大于零。默认字典缓存类型是 memory；none 禁用缓存。

公共类型和公共值的 tenant_id/client_id 同为 NULL 或为 0/default。Redis 模式下的字典选项查询仅加载这些行。内置 RedisDictionaryCacheAutoConfiguration 在组件启用、cache-type 为 redis 且没有自定义 DictionaryCache 时注册缓存。通过 DictionaryService 的业务方法更新，写事务提交后失效，回滚保留原值。查询失败回源 MySQL，断连期间主动刷新返回失败；恢复后由业务授权管理端刷新对应类型，或等待旧键过期。缓存键使用类型编码，应用负责保护管理接口。
