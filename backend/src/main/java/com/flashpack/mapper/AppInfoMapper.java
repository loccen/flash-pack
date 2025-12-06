package com.flashpack.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.flashpack.entity.AppInfo;
import org.apache.ibatis.annotations.Mapper;

/**
 * 应用信息 Mapper
 */
@Mapper
public interface AppInfoMapper extends BaseMapper<AppInfo> {
}
