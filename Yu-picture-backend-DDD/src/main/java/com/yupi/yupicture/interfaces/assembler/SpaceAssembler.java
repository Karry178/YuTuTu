package com.yupi.yupicture.interfaces.assembler;

import cn.hutool.json.JSONUtil;
import com.yupi.yupicture.domain.picture.entity.Picture;
import com.yupi.yupicture.domain.space.entity.Space;
import com.yupi.yupicture.interfaces.dto.picture.PictureEditRequest;
import com.yupi.yupicture.interfaces.dto.picture.PictureUpdateRequest;
import com.yupi.yupicture.interfaces.dto.space.SpaceAddRequest;
import com.yupi.yupicture.interfaces.dto.space.SpaceEditRequest;
import com.yupi.yupicture.interfaces.dto.space.SpaceUpdateRequest;
import org.springframework.beans.BeanUtils;

/**
 * 【DDD】空间对象转换 -> 提取Controller层的对象转换方法
 */
public class SpaceAssembler {

	public static Space toSpaceEntity(SpaceEditRequest request) {
		Space space = new Space();
		BeanUtils.copyProperties(request, space);
		return space;
	}


	public static Space toSpaceEntity(SpaceUpdateRequest request) {
		Space space = new Space();
		BeanUtils.copyProperties(request, space);
		return space;
	}


	public static Space toSpaceEntity(SpaceAddRequest request) {
		Space space = new Space();
		BeanUtils.copyProperties(request, space);
		return space;
	}
}
