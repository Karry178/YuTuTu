package com.yupi.yupicture.interfaces.assembler;

import com.yupi.yupicture.domain.user.entity.User;
import com.yupi.yupicture.interfaces.dto.user.UserAddRequest;
import com.yupi.yupicture.interfaces.dto.user.UserUpdateRequest;
import org.springframework.beans.BeanUtils;

/**
 * 【DDD】用户对象转换 -> 提取Controller层的对象转换方法
 */
public class UserAssembler {

	/**
	 * 新增用户方法中转换
	 *
	 * @param request
	 * @return
	 */
	public static User toUserEntity(UserAddRequest request) {
		User user = new User();
		BeanUtils.copyProperties(request, user);
		return user;
	}


	/**
	 * 更新用户方法中转换
	 *
	 * @param request
	 * @return
	 */
	public static User toUserEntity(UserUpdateRequest request) {
		User user = new User();
		BeanUtils.copyProperties(request, user);
		return user;
	}
}
