package com.yupi.yupicture.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.yupi.yupicture.domain.space.entity.Space;
import com.yupi.yupicture.domain.space.repository.SpaceRepository;
import com.yupi.yupicture.infrastructure.mapper.SpaceMapper;
import org.springframework.stereotype.Service;

/**
 * 【DDD】空间用户仓储实现类
 */
@Service
public class SpaceUserRepositoryImpl extends ServiceImpl<SpaceMapper, Space> implements SpaceRepository {
}
