package com.yupi.yupicture.application.service.impl;

import cn.hutool.core.collection.CollUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.yupi.yupicture.application.service.PictureApplicationService;
import com.yupi.yupicture.application.service.UserApplicationService;
import com.yupi.yupicture.domain.picture.service.impl.PictureDomainService;
import com.yupi.yupicture.infrastructure.api.aliyunai.model.CreateOutPaintingTaskResponse;
import com.yupi.yupicture.infrastructure.exception.BusinessException;
import com.yupi.yupicture.infrastructure.exception.ErrorCode;
import com.yupi.yupicture.interfaces.dto.picture.*;
import com.yupi.yupicture.domain.picture.entity.Picture;
import com.yupi.yupicture.domain.user.entity.User;
import com.yupi.yupicture.interfaces.vo.picture.PictureVO;
import com.yupi.yupicture.interfaces.vo.user.UserVO;
import com.yupi.yupicture.infrastructure.mapper.PictureMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;

/**
 * @author 17832
 * @description 针对表【picture(图片)】的数据库操作Service实现
 * @createDate 2025-11-10 22:41:52
 */
@Service
@Slf4j
public class PictureApplicationServiceImpl extends ServiceImpl<PictureMapper, Picture>
        implements PictureApplicationService {

    // 上传图片，需要引用FileManager (已废弃，用下面俩)
    /*@Resource
    private FileManager fileManager;*/

    // 引入UserService
    @Resource
    private UserApplicationService userApplicationService;

    // 【DDD】引入图片领域服务 - PictureDomainService
    @Resource
    private PictureDomainService pictureDomainService;


    @Override
    public void validPicture(Picture picture) {
        if (picture == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        picture.validPicture();
    }

    /**
     * 用户上传图片 -> 【DDD】按照理论，这个uploadPicture方法不能下沉到领域服务，因为这个方法里面涉及到另一个内容 - space
     * -> 但是实际上可以直接下沉，问题不大，不下沉则改造成本太大
     *
     * @param inputSource          前端传来的上传的图片文件/Url
     * @param pictureUploadRequest 用户上传图片请求体，里面只有id，方便修改图片
     * @param loginUser            登录用户-目的是判断用户有无权限上传图片
     * @return
     */
    @Override
    public PictureVO uploadPicture(Object inputSource, PictureUploadRequest pictureUploadRequest, User loginUser) {
        // 【DDD】相关方法都下沉到PictureDomainService中了，直接调用

        return pictureDomainService.uploadPicture(inputSource, pictureUploadRequest, loginUser);
    }


    /**
     * 获取查询图片对象
     * -> 【DDD】QueryWrapper可以直接下沉到PictureDomainService
     *
     * @param pictureQueryRequest 图片查询请求
     * @return
     */
    @Override
    public QueryWrapper<Picture> getQueryWrapper(PictureQueryRequest pictureQueryRequest) {
        // 【DDD】QueryWrapper直接下沉到PictureDomainService中
        return pictureDomainService.getQueryWrapper(pictureQueryRequest);
    }


    /**
     * 用户获取图片，只能看到VO的图片（获取单条数据）
     * -> 【DDD】因为调用了用户服务，所以无法直接下沉到Domain的服务层
     *
     * @param picture
     * @param request
     * @return
     */
    @Override
    public PictureVO getPictureVO(Picture picture, HttpServletRequest request) {
        // 对象转封装类 - 先调用方法
        PictureVO pictureVO = PictureVO.objToVo(picture);
        // 关联查询用户信息 - 查看是谁传入的这张图片
        Long userId = picture.getUserId();
        if (userId != null && userId > 0) {
            // 调用userService根据Id查用户方法获取用户
            User user = userApplicationService.getById(userId);
            UserVO userVO = userApplicationService.getUserVO(user); // 对查出的用户再设置一次脱敏
            pictureVO.setUser(userVO);
        }
        return pictureVO;
    }


    /**
     * 分页获取图片封装列表（获取分页数据）
     * -> 【DDD】这个方法无法下沉到Domain了，因为已经调用了相关的领域服务，保留这段逻辑
     *
     * @param picturePage 分页
     * @param request     登录用户
     * @return
     */
    @Override
    public Page<PictureVO> getPictureVOPage(Page<Picture> picturePage, HttpServletRequest request) {
        // 1.首先取出分页的值，并用列表接收
        List<Picture> pictureList = picturePage.getRecords();
        // 2.新建一个分页对象,并获取全部参数
        Page<PictureVO> pictureVOPage = new Page<>(picturePage.getCurrent(), picturePage.getSize(), picturePage.getTotal());

        // 3.判断：如果分页列表为空，直接返回分页
        if (CollUtil.isEmpty(pictureList)) {
            // 并获取数据到一个空列表中
            pictureVOPage.setRecords(Collections.emptyList());
            return pictureVOPage;
        }

        // 4.【下面都是重点】否则，要先把对象列表封装为VO列表 -> stream流,map过滤：每一次都把实体类转VO类
        List<PictureVO> pictureVOList = pictureList.stream()
                .map(PictureVO::objToVo)
                .collect(Collectors.toList());
        // 5.【重要】关联查询用户信息：通过stream流 -> 先获取图片列表中所有用户id的集合，然后，stream流获取用户id与图片对应
        Set<Long> userIdSet = pictureList.stream().map(Picture::getUserId).collect(Collectors.toSet());
        // 从图片获取到的用户ID集合中从数据库查询多条列表，然后给用户id分组放在Map中
        // 【DDD】该方法无法下沉到Domain的原因：已经调用了领域服务userApplicationService了，所以变成了领域服务。
        Map<Long, List<User>> userIdUserListMap = userApplicationService.listByIds(userIdSet).stream().collect(Collectors.groupingBy(User::getId));

        // 6.遍历循环封装类拿到数据，填充信息
        // 从pictureVOList中根据userId匹配，找到map中哪一个用户应该填充给该图片
        pictureVOList.forEach(pictureVO -> {
            // 先从图片VO获取用户id
            Long userId = pictureVO.getUserId();
            // 定义user为null
            User user = null;
            // 再判断Map中有无userId的key，有就取出并赋值给user
            if (userIdUserListMap.containsKey(userId)) {
                user = userIdUserListMap.get(userId).get(0);
            }
            // 把对应的user转为封装类设置给picture的VO对象 - 意思是通过图片看到上传人的VO信息
            pictureVO.setUser(userApplicationService.getUserVO(user));
        });

        // 设置分页值给分页列表
        pictureVOPage.setRecords(pictureVOList);
        return pictureVOPage;
    }


    /**
     * 图片审核
     * -> 【DDD】未调用其余服务，直接下沉即可
     *
     * @param pictureReviewRequest 图片审核请求
     * @param loginUser            登录用户
     */
    @Override
    public void doPictureReview(PictureReviewRequest pictureReviewRequest, User loginUser) {
        // 【DDD】直接下沉
        pictureDomainService.doPictureReview(pictureReviewRequest, loginUser);
    }


    /**
     * 填充审核参数
     * -> 【DDD】参数为2个实体类，但是DDD操作要放在领域服务或应用服务中，而不是实体类中
     *
     * @param picture
     * @param loginUser
     */
    @Override
    public void fillReviewParams(Picture picture, User loginUser) {
        // 【DDD】下沉到领域服务中
        pictureDomainService.fillReviewParams(picture, loginUser);
    }


    /**
     * 批量抓取和创建图片 ->【DDD】下沉
     *
     * @param pictureUploadByBatchRequest 批量抓取图片请求
     * @param loginUser                   登录用户
     * @return 成功创建的图片数
     */
    @Override
    public Integer uploadPictureByBatch(PictureUploadByBatchRequest pictureUploadByBatchRequest, User loginUser) {
        // 【DDD】下沉到领域服务
        return pictureDomainService.uploadPictureByBatch(pictureUploadByBatchRequest, loginUser);
    }


    /**
     * 清理图片文件 -> 【DDD】继续下沉
     *
     * @param oldPicture 要清理的图片
     */
    @Override
    @Async
    public void clearPictureFile(Picture oldPicture) {
        // 【DDD】下沉
        pictureDomainService.clearPictureFile(oldPicture);
    }


    /**
     * 删除图片：要进行额度更新，只有私有空间才更新空间额度！
     * -> 【DDD】下沉到领域服务
     *
     * @param pictureId
     * @param loginUser
     */
    @Override
    public void deletePicture(long pictureId, User loginUser) {
        // -> 【DDD】下沉到领域服务
        pictureDomainService.deletePicture(pictureId, loginUser);
    }


    /**
     * 校验空间图片的权限
     * -> 【DDD】下沉到领域服务
     *
     * @param loginUser
     * @param picture
     */
    @Override
    public void checkPictureAuth(User loginUser, Picture picture) {
        // -> 【DDD】下沉到领域服务
        pictureDomainService.checkPictureAuth(loginUser, picture);
    }


    /**
     * 编辑图片
     * -> 【DDD】下沉到领域服务
     *
     * @param picture
     * @param loginUser
     */
    @Override
    public void editPicture(Picture picture, User loginUser) {
        // -> 【DDD】下沉到领域服务
        pictureDomainService.editPicture(picture, loginUser);
    }


    /**
     * 根据颜色搜索个人空间中的图片
     * -> 【DDD】下沉到领域服务
     *
     * @param spaceId   图片Id
     * @param picColor  图片颜色
     * @param loginUser 登录用户
     * @return
     */
    @Override
    public List<PictureVO> searchPictureByColor(Long spaceId, String picColor, User loginUser) {
        // -> 【DDD】下沉到领域服务
        return pictureDomainService.searchPictureByColor(spaceId, picColor, loginUser);
    }


    /**
     * 批量编辑图片
     * -> 【DDD】下沉到领域服务
     *
     * @param pictureEditByBatchRequest
     * @param loginUser
     */
    @Override
    public void editPictureByBatch(PictureEditByBatchRequest pictureEditByBatchRequest, User loginUser) {
        // -> 【DDD】下沉到领域服务
        pictureDomainService.editPictureByBatch(pictureEditByBatchRequest, loginUser);
    }


    /**
     * 【阿里云】创建扩图任务
     * -> 【DDD】下沉到领域服务
     *
     * @param createPictureOutPaintingTaskRequest
     * @param loginUser
     * @return
     */
    @Override
    public CreateOutPaintingTaskResponse createPictureOutPaintingTask(CreatePictureOutPaintingTaskRequest createPictureOutPaintingTaskRequest, User loginUser) {
        // -> 【DDD】下沉到领域服务
        return pictureDomainService.createPictureOutPaintingTask(createPictureOutPaintingTaskRequest, loginUser);
    }
}




