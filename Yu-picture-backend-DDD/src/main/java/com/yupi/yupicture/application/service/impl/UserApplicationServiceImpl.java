package com.yupi.yupicture.application.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yupi.yupicture.domain.user.service.UserDomainService;
import com.yupi.yupicture.infrastructure.common.DeleteRequest;
import com.yupi.yupicture.infrastructure.exception.BusinessException;
import com.yupi.yupicture.infrastructure.exception.ErrorCode;
import com.yupi.yupicture.infrastructure.exception.ThrowUtils;
import com.yupi.yupicture.interfaces.dto.user.UserLoginRequest;
import com.yupi.yupicture.interfaces.dto.user.UserQueryRequest;
import com.yupi.yupicture.domain.user.entity.User;
import com.yupi.yupicture.interfaces.dto.user.UserRegisterRequest;
import com.yupi.yupicture.interfaces.vo.user.LoginUserVO;
import com.yupi.yupicture.interfaces.vo.user.UserVO;
import com.yupi.yupicture.application.service.UserApplicationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Set;


/**
 * @author Karry178
 * @description 针对表【user(用户)】的数据库操作Service实现
 * @createDate 2025-11-05 16:28:51
 */
@Service
@Slf4j
public class UserApplicationServiceImpl implements UserApplicationService {

    // 【DDD】上层调用下层，让领域调用下层的Domain对应方法
    @Resource
    private UserDomainService userDomainService;

    /**
     * 用户注册的接口
     * 参数可以直接传已经写好的dto类：UserRegisterRequest，里面也是这三个参数
     * -> 【DDD】校验下沉到实体类，其余方法下沉到用户领域中
     * -> 【DDD】从单独参数转为对应请求
     *
     * @param userRegisterRequest   用户注册请求
     * @return 新用户id
     */
    @Override
    public long userRegister(UserRegisterRequest userRegisterRequest) {

        // 【DDD】如果参数不为空，拿到用户注册请求中的参数值 -> 从UserController层的UserRegister方法中转移
        String userAccount = userRegisterRequest.getUserAccount();
        String userPassword = userRegisterRequest.getUserPassword();
        String checkPassword = userRegisterRequest.getCheckPassword();

        // 校验参数 -> (已转移)【DDD】纯业务逻辑，按标准DDD驱动设计需要拆分到实体类中 -> 下沉到用户领域的entity中，使用充血模型
        // 校验 -> 再从实体类中调用校验方法
        User.validUserRegister(userAccount, userPassword, checkPassword);

        // 【DDD】转移参数校验后的userRegister方法便可以下沉到 用户领域 中，因为该方法没涉及到跨领域调用，只有User相关服务、数据库 -> 将该方法下沉到userDomainService中相同的方法，调用
        // 执行
        return userDomainService.userRegister(userAccount, userPassword, checkPassword);
    }


    /**
     * 自定义一个加密方法,并打@Override注解，变成一个接口(为了让其成为公共方法使用)
     * -> 【DDD】加密方法可以下沉到实体类或用户领域中
     *
     * @param userPassword 用户密码
     * @return 加密后的密码
     */
    @Override
    public String getEncryptPassword(String userPassword) {
        // 加密方法可以下沉到 实体类User中 或 服务层UserDomainService中 -> 这次选后者
        return userDomainService.getEncryptPassword(userPassword);
    }


    /**
     * 用户登录
     * -> 【DDD】校验下沉到实体类，其余方法下沉到用户领域中
     * -> 【DDD】从单独参数转为对应请求
     *
     * @param userLoginRequest  用户登录请求
     * @param request 登录
     * @return 登录成功
     */
    @Override
    public LoginUserVO userLogin(UserLoginRequest userLoginRequest, HttpServletRequest request) {
        // 【DDD】如果参数不为空，拿到用户登录请求中的参数值 -> 从UserController层的UserLogin方法中转移
        String userAccount = userLoginRequest.getUserAccount();
        String userPassword = userLoginRequest.getUserPassword();

        // 1.校验 -> 【DDD】校验业务下沉到实体类中
        User.validUserLogin(userAccount, userPassword);

        // 2.执行 -> 同userRegister方法，均下沉到userDomainService中了
        return userDomainService.userLogin(userAccount, userPassword, request);
    }


    /**
     * 获取脱敏后的用户登录信息
     * ->【DDD】未调用其他的业务服务和领域，可以下沉到用户领域中
     *
     * @param user 用户信息
     * @return 脱敏后的loginUserVO
     */
    @Override
    public LoginUserVO getLoginUserVO(User user) {
        //【DDD】未调用其他的业务服务和领域，可以下沉到用户领域中
        return userDomainService.getLoginUserVO(user);
    }


    /**
     * 获取脱敏后的用户信息
     * 应用场景：普通用户查其他人信息
     * ->【DDD】未调用其他的业务服务和领域，可以下沉到用户领域中
     *
     * @param user 用户信息
     * @return 脱敏后的UserVO
     */
    @Override
    public UserVO getUserVO(User user) {
        //【DDD】未调用其他的业务服务和领域，可以下沉到用户领域中
        return userDomainService.getUserVO(user);
    }


    /**
     * 获取脱敏后的用户信息列表(给管理员用的功能)
     * ->【DDD】未调用其他的业务服务和领域，可以下沉到用户领域中
     *
     * @param userList 用户列表信息
     * @return 脱敏后的UserVO列表
     */
    @Override
    public List<UserVO> getUserVOList(List<User> userList) {
        // ->【DDD】未调用其他的业务服务和领域，可以下沉到用户领域中
        return userDomainService.getUserVOList(userList);
    }


    /**
     * 获取当前登录用户 -> 只在系统内部调用的方法，还没有到封装到前端的阶段
     * -> 【DDD】未调用其他的业务服务和领域，可以下沉到用户领域中
     *
     * @param request 登录用户请求
     * @return 返回当前登录用户信息
     */
    @Override
    public User getLoginUser(HttpServletRequest request) {
        // 【DDD】未调用其他的业务服务和领域，可以下沉到用户领域中
        return userDomainService.getLoginUser(request);
    }


    /**
     * 用户退出登录(或者说广义上的用户注销)
     * ->【DDD】未调用其他的业务服务和领域，可以下沉到用户领域中
     *
     * @param request 登录请求
     * @return
     */
    @Override
    public boolean userLogout(HttpServletRequest request) {
        // ->【DDD】未调用其他的业务服务和领域，可以下沉到用户领域中
        return userDomainService.userLogout(request);
    }


    /**
     * 【通用查表模板】获取查询条件 -> 作用：把Java对象转换为MyBatis需要的QueryWrapper
     * ->【DDD】未调用其他的业务服务和领域，可以下沉到用户领域中
     *
     * @param userQueryRequest 用户查询请求
     * @return 查询结果
     */
    @Override
    public QueryWrapper<User> getQueryWrapper(UserQueryRequest userQueryRequest) {
        // ->【DDD】未调用其他的业务服务和领域，可以下沉到用户领域中
        return userDomainService.getQueryWrapper(userQueryRequest);
    }


    // 【DDD】标准的DDD不允许服务层调用了下层的Domain领域后，再去集成其余的类：如MyBatisPlus提供的IService
    // -> 所以需要自主实现对应Controller层中继承自MyBatis-Plus的方法
    @Override
    public User getUserById(long id) {
        ThrowUtils.throwIf(id <= 0, ErrorCode.PARAMS_ERROR);
        User user = userDomainService.getById(id);
        ThrowUtils.throwIf(user == null, ErrorCode.NOT_FOUND_ERROR);
        return user;
    }


    @Override
    public UserVO getUserVOById(long id) {
        return userDomainService.getUserVO(getUserById(id));
    }


    @Override
    public boolean deleteUser(DeleteRequest deleteRequest) {
        if (deleteRequest == null || deleteRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        return userDomainService.removeById(deleteRequest.getId());
    }


    /**
     * 【DDD】抽取Controller层的获取UserVO列表的方法，然后让Controller层调用
     *
     * @param userQueryRequest
     * @return
     */
    @Override
    public Page<UserVO> listUserVOPage(UserQueryRequest userQueryRequest) {
        ThrowUtils.throwIf(userQueryRequest == null, ErrorCode.PARAMS_ERROR);
        int current = userQueryRequest.getCurrent();
        int size = userQueryRequest.getPageSize();
        Page<User> userPage = userDomainService.page(new Page<>(current, size),
                userDomainService.getQueryWrapper(userQueryRequest));
        Page<UserVO> userVOPage = new Page<>(current, size, userPage.getTotal());
        List<UserVO> userVO = userDomainService.getUserVOList(userPage.getRecords());
        userVOPage.setRecords(userVO);
        return userVOPage;
    }


    // 【DDD】下面为补全去掉继承MybatisPlus的方法
    @Override
    public List<User> listByIds(Set<Long> userIdSet) {
        return userDomainService.listByIds(userIdSet);
    }


    // 【DDD】从Controller层的addUser中抽取 -> 而且原本该方法调用的userApplicationService需要修改为userDomainService，进一步下沉
    @Override
    public long saveUser(User userEntity) {
        // 赋值给user后，再给user一些默认值
        // 默认密码统一为1-8，但是要先使用加盐加密的方法encryptPassword()再保存数据库
        final String DEFAULT_PASSWORD = "12345678";
        String encryptPassword = userDomainService.getEncryptPassword(DEFAULT_PASSWORD);
        userEntity.setUserPassword(encryptPassword);

        // 调用UserService，保存用户到数据库,最后返回保存的用户id
        boolean result = userDomainService.saveUser(userEntity);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR, "添加用户失败");
        return userEntity.getId();
    }

    @Override
    public User getById(long id) {
        return userDomainService.getById(id);
    }

    @Override
    public Boolean removeById(Long id) {
        return userDomainService.removeById(id);
    }

    @Override
    public void updateUser(User user) {
        boolean result = userDomainService.updateById(user);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
    }

    @Override
    public Page<User> page(Page<User> userPage, QueryWrapper<User> queryWrapper) {
        return userDomainService.page(userPage, queryWrapper);
    }
}




