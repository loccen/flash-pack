package com.flashpack.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.flashpack.entity.BuildTask;
import org.apache.ibatis.annotations.Mapper;

/**
 * 构建任务 Mapper
 */
@Mapper
public interface BuildTaskMapper extends BaseMapper<BuildTask> {
}
