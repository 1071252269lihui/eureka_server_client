-- config_param ddl
CREATE TABLE `config_param` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'id',
  `key` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '配置键',
  `value` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '配置键的值',
  `profile` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '应用环境，dev、test、prod',
  `application` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '应用名称',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='spring boot config server 保存的其他应用的配置项';
