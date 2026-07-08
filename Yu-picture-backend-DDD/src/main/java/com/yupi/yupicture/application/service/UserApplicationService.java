package com.yupi.yupicture.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yupi.yupicture.infrastructure.common.DeleteRequest;
import com.yupi.yupicture.interfaces.dto.user.UserLoginRequest;
import com.yupi.yupicture.interfaces.dto.user.UserQueryRequest;
import com.yupi.yupicture.domain.user.entity.User;
import com.yupi.yupicture.interfaces.dto.user.UserRegisterRequest;
import com.yupi.yupicture.interfaces.vo.user.LoginUserVO;
import com.yupi.yupicture.interfaces.vo.user.UserVO;

import javax.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Set;

/**
 * @author Karry178
 * @description 针对表【user(用户)】的数据库操作Service
 * @createDate 2025-11-05 16:28:51
 */
public interface UserApplicationService {

	/**
	 * 用户注册的接口 -> 【DDD】从单独参数转为对应请求
	 * 参数可以直接传已经写好的dto类：UserRegisterRequest，里面也是这三个参数
	 *
	 * @param userRegisterRequest   用户注册
	 * @return 新用户id
	 */
	long userRegister(UserRegisterRequest userRegisterRequest);


	/**
	 * 自定义一个加密方法,使用Encrypt算法,并打@Override注解，变成一个接口(为了让其成为公共方法使用)
	 *
	 * @param userPassword 用户密码
	 * @return 加密后的密码
	 */
	String getEncryptPassword(String userPassword);


	/**
	 * 用户登录 -> 【DDD】从单独参数转为对应请求
	 *
	 * @param userLoginRequest 用户登录请求
	 * @param request 登录
	 * @return 登录成功
	 */
	LoginUserVO userLogin(UserLoginRequest userLoginRequest, HttpServletRequest request);


	/**
	 * 获取脱敏后的登录用户信息
	 *
	 * @param user 用户信息
	 * @return 脱敏后的loginUserVO
	 */
	LoginUserVO getLoginUserVO(User user);


	/**
	 * 获取脱敏后的用户信息
	 * 应用场景：普通用户查其他人信息
	 *
	 * @param user 用户信息
	 * @return 脱敏后的UserVO
	 */
	UserVO getUserVO(User user);


	/**
	 * 获取脱敏后的用户信息列表(给管理员用的功能)
	 *
	 * @param userLst 用户信息
	 * @return 脱敏后的UserVO列表
	 */
	List<UserVO> getUserVOList(List<User> userLst);


	/**
	 * 获取当前登录用户 -> 只在系统内部调用的方法，还没有到封装到前端的阶段
	 *
	 * @param request 登录用户请求
	 * @return 返回当前登录用户信息
	 */
	User getLoginUser(HttpServletRequest request);


	/**
	 * 用户退出登录(或者说广义上的用户注销)
	 *
	 * @param request 登录请求
	 * @return
	 */
	boolean userLogout(HttpServletRequest request);


	/**
	 * 【通用查表模板】获取查询条件 -> 作用：把Java对象转换为MyBatis需要的QueryWrapper
	 *
	 * @param userQueryRequest 用户查询请求
	 * @return 查询结果
	 */
	QueryWrapper<User> getQueryWrapper(UserQueryRequest userQueryRequest);

	// 【DDD】标准的DDD不允许服务层调用了下层的Domain领域后，再去集成其余的类：如MyBatisPlus提供的IService
	// -> 所以需要自主实现对应Controller层中继承自MyBatis-Plus的方法
	User getById(long id);

	Boolean removeById(Long id);

	void updateUser(User user);

	Page<User> page(Page<User> userPage, QueryWrapper<User> queryWrapper);

	List<User> listByIds(Set<Long> userIdSet);

	User getUserById(long id);

    UserVO getUserVOById(long id);

    boolean deleteUser(DeleteRequest deleteRequest);

    Page<UserVO> listUserVOPage(UserQueryRequest userQueryRequest);

	long saveUser(User userEntity);
}
