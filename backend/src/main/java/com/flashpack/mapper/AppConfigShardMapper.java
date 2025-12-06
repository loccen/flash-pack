package com.flashpack.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.flashpack.entity.AppConfigShard;
import org.apache.ibatis.annotations.Mapper;

/**
 * 配置分片 Mapper
 */
@Mapper
public interface AppConfigShardMapper extends BaseMapper<AppConfigShard> {
}
