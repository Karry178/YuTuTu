package com.yupi.yupicture.interfaces.controller;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yupi.yupicture.domain.user.service.UserDomainService;
import com.yupi.yupicture.infrastructure.annotation.AuthCheck;
import com.yupi.yupicture.infrastructure.common.BaseResponse;
import com.yupi.yupicture.infrastructure.common.DeleteRequest;
import com.yupi.yupicture.infrastructure.common.ResultUtils;
import com.yupi.yupicture.infrastructure.exception.BusinessException;
import com.yupi.yupicture.infrastructure.exception.ErrorCode;
import com.yupi.yupicture.infrastructure.exception.ThrowUtils;
import com.yupi.yupicture.interfaces.assembler.UserAssembler;
import com.yupi.yupicture.interfaces.dto.user.*;
import com.yupi.yupicture.domain.user.constant.UserConstant;
import com.yupi.yupicture.domain.user.entity.User;
import com.yupi.yupicture.interfaces.vo.user.LoginUserVO;
import com.yupi.yupicture.interfaces.vo.user.UserVO;
import com.yupi.yupicture.application.service.UserApplicationService;
import org.springframework.beans.BeanUtils;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.util.List;

// @RestController 表示按照Restful风格返回数据的接口类
@RestController
// @RequestMapping("/") 表示该类下的所有接口，都以/开头
@RequestMapping("/user")
public class UserController {

    // 使用@Resource注解，引入UserService
    @Resource
    private UserApplicationService userApplicationService;


    /**
     * 用户注册接口
     *
     * @param userRegisterRequest 自己定义的用户注册请求，因为是一个对象，所以要加上@RequestBody
     * @return
     */
    @PostMapping("/register")
    public BaseResponse<Long> userRegister(@RequestBody UserRegisterRequest userRegisterRequest) {
        // 1.判断参数是否为空值 -> 使用ThrowUtils方法
        ThrowUtils.throwIf(userRegisterRequest == null, ErrorCode.PARAMS_ERROR);
        // 2.获取用户注册请求的参数 -> 【DDD】从Controller层转移到UserApplicationServiceImpl对应的实现中
        // 3.【重要】调用Service中的用户注册接口，并传入对应的值 操作
        long result = userApplicationService.userRegister(userRegisterRequest);
        return ResultUtils.success(result);
    }


    /**
     * 登录用户
     *
     * @param userLoginRequest 用户登录请求类
     * @param request          登录请求
     * @return 返回loginUsrVO给前端脱敏后的结果
     */
    @PostMapping("/login")
    public BaseResponse<LoginUserVO> userLogin(@RequestBody UserLoginRequest userLoginRequest, HttpServletRequest request) {
        // 1.判断参数是否为空值
        ThrowUtils.throwIf(userLoginRequest == null, ErrorCode.PARAMS_ERROR);
        // 2.如果有值，拿到用户登录请求的参数值 -> 【DDD】转移到UserApplicationServiceImpl中
        // 3.调用Service层用户登录接口，传入对应的值
        LoginUserVO loginUserVO = userApplicationService.userLogin(userLoginRequest, request);
        return ResultUtils.success(loginUserVO);
    }


    /**
     * 前端获取当前登录用户，这一步就是前端获取了，返回给前端loginUserVO即可
     *
     * @param request 登录请求
     * @return loginUserVO
     */
    @GetMapping("/get/login")
    public BaseResponse<LoginUserVO> getLoginUser(HttpServletRequest request) {
        // 1.调用Service层的getLoginUser方法
        User loginUser = userApplicationService.getLoginUser(request);
        // 2.成功就返回结果：通过UserService层的脱敏方法loginUserVO返回
        return ResultUtils.success(userApplicationService.getLoginUserVO(loginUser));
    }


    /**
     * 用户退出登录
     *
     * @param request
     * @return
     */
    @PostMapping("/logout")
    public BaseResponse<Boolean> userLogout(HttpServletRequest request) {
        // 加入校验，验证request是否为空值
        ThrowUtils.throwIf(request == null, ErrorCode.NOT_LOGIN_ERROR);
        // 调用userService中的userLogout接口
        boolean result = userApplicationService.userLogout(request);
        return ResultUtils.success(result);
    }


    /**
     * 【增】添加用户
     * -> 【DDD】重点修改
     *
     * @param userAddRequest 新增用户请求
     * @return 用户id
     */
    @PostMapping("/add")
    // AOP切面：一定要明确增加用户的权限，只有管理员可以添加
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Long> addUser(@RequestBody UserAddRequest userAddRequest) {
        // 1.校验参数
        ThrowUtils.throwIf(userAddRequest == null, ErrorCode.PARAMS_ERROR);

        // 2.新建User对象，然后把原始值userAddRequest赋值给目标值user -> 【DDD】调用提取出的用户对象转换方法
        User userEntity = UserAssembler.toUserEntity(userAddRequest);

        // 【DDD】把保存新用户信息的方法提取到UserApplicationService中，再调用
        return ResultUtils.success(userApplicationService.saveUser(userEntity));
    }


    /**
     * 【查】根据id获取用户(仅管理员)
     * @param id 用户id
     * @return 用户信息
     */
    @GetMapping("/get")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<User> getUserById(long id) {
        // 1.校验
        ThrowUtils.throwIf(id <= 0, ErrorCode.PARAMS_ERROR);

        // 2.从UserService中根据id获取用户信息
        User user = userApplicationService.getById(id);
          // 如果获取的用户不存在，报错：请求参数不存在
        ThrowUtils.throwIf(user == null, ErrorCode.NOT_FOUND_ERROR);
        return ResultUtils.success(user);
    }


    /**
     * 【增】根据用户id获取包装类，脱敏后返回给用户
     * @param id 用户id
     * @return 脱敏后的用户信息
     */
    @GetMapping("/get/vo")
    public BaseResponse<UserVO> getUserVOById(long id) {
        // 1.根据id查询用户信息可以直接调用上面getUserById的方法，不用重写
        BaseResponse<User> response = getUserById(id);

        // 2.从上面获取的用户信息response中获取数据，最后调用UserService中脱敏方法返回给用户
        User user = response.getData();
        return ResultUtils.success(userApplicationService.getUserVO(user));
    }


    /**
     * 【删】根据通用删除请求删除用户 [只有管理员可以删除]
     * @param deleteRequest 通用删除请求
     * @return 是否删除
     */
    @PostMapping("/delete")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> deleteUser(@RequestBody DeleteRequest deleteRequest) {
        // 1.校验
        if (deleteRequest == null || deleteRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        // 2.否则，调用UserService中remove方法，按id删除用户
        boolean removeById = userApplicationService.deleteUser(deleteRequest);
        return ResultUtils.success(removeById);
    }


    /**
     * 【改】根据用户更新请求 更新用户信息 [只可以管理员更新]
     * @param userUpdateRequest 用户更新请求
     * @return
     */
    @PostMapping("/update")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> updateUser(@RequestBody UserUpdateRequest userUpdateRequest) {
        // 1.校验
        if (userUpdateRequest == null || userUpdateRequest.getId() == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        // 2.新建User对象，并把userUpdateRequest赋值给user -> 【DDD】对象转换，调用UserAssembler
        User userEntity = UserAssembler.toUserEntity(userUpdateRequest);

        // 3.调用UserService，传入新用户的信息，更新用户信息
        userApplicationService.updateUser(userEntity);
        return ResultUtils.success(true);
    }


    /**
     * 【重要 - 分页查询】
     * 先拿到当前页数和每页最大条数的参数信息，然后创建一个Page对象，并且新建一个返回给前端的PageVO对象
     * 取出原本的userList表转换为userListVO表，最后返回分页后的userVOList分页表
     * -> 【DDD】直接从UserApplicationServiceImpl中调用listUserVOPage()方法
     *
     * @param userQueryRequest 用户查询请求
     * @return userVOPage 返回给前端的用户分页表
     */
    @PostMapping("/list/page/vo")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Page<UserVO>> listUserVOByPage(@RequestBody UserQueryRequest userQueryRequest) {
        // 1.参数校验
        ThrowUtils.throwIf(userQueryRequest == null, ErrorCode.PARAMS_ERROR);

        // 2.取出原本的userList，转为需要的userVOList
          // -> 【DDD】直接接收listUserVOPage
        return ResultUtils.success(userApplicationService.listUserVOPage(userQueryRequest));
    }
}
