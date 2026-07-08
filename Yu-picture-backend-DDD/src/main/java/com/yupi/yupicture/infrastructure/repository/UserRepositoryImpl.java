package com.yupi.yupicture.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.yupi.yupicture.domain.user.entity.User;
import com.yupi.yupicture.domain.user.repository.UserRepository;
import com.yupi.yupicture.infrastructure.mapper.UserMapper;
import org.springframework.stereotype.Service;

/**
 * 用户仓储实现
 * <p>
 * 用户领域domain的UserRepository的实现类 -> 继承MyBatis-Plus的Service实现类
 * -> 并且实现了用户领域的仓储接口UserRepository (后续如果换实现类，领域不用改，只需修改基础设施层代码，业务逻辑不需要改)
 */
@Service
public class UserRepositoryImpl extends ServiceImpl<UserMapper, User> implements UserRepository {
}
