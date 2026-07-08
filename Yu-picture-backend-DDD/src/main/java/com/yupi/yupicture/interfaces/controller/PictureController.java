package com.yupi.yupicture.interfaces.controller;

import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.yupi.yupicture.application.service.PictureApplicationService;
import com.yupi.yupicture.application.service.UserApplicationService;
import com.yupi.yupicture.infrastructure.annotation.AuthCheck;
import com.yupi.yupicture.infrastructure.api.aliyunai.AliYunAiApi;
import com.yupi.yupicture.infrastructure.api.aliyunai.model.CreateOutPaintingTaskResponse;
import com.yupi.yupicture.infrastructure.api.aliyunai.model.GetOutPaintingTaskResponse;
import com.yupi.yupicture.infrastructure.api.imagesearch.baidu.ImageSearchApiFacade;
import com.yupi.yupicture.infrastructure.api.imagesearch.baidu.model.ImageSearchResult;
import com.yupi.yupicture.infrastructure.common.BaseResponse;
import com.yupi.yupicture.infrastructure.common.DeleteRequest;
import com.yupi.yupicture.infrastructure.common.ResultUtils;
import com.yupi.yupicture.infrastructure.exception.BusinessException;
import com.yupi.yupicture.infrastructure.exception.ErrorCode;
import com.yupi.yupicture.infrastructure.exception.ThrowUtils;
import com.yupi.yupicture.interfaces.assembler.PictureAssembler;
import com.yupi.yupicture.interfaces.dto.picture.*;
import com.yupi.yupicture.shared.auth.SpaceUserAuthManager;
import com.yupi.yupicture.shared.auth.StpKit;
import com.yupi.yupicture.shared.auth.annotation.SaSpaceCheckPermission;
import com.yupi.yupicture.shared.auth.model.SpaceUserPermissionConstant;
import com.yupi.yupicture.domain.user.constant.UserConstant;
import com.yupi.yupicture.domain.picture.entity.Picture;
import com.yupi.yupicture.domain.space.entity.Space;
import com.yupi.yupicture.domain.user.entity.User;
import com.yupi.yupicture.domain.picture.valueobject.PictureReviewStatusEnum;
import com.yupi.yupicture.interfaces.vo.picture.PictureTagCategory;
import com.yupi.yupicture.interfaces.vo.picture.PictureVO;
import com.yupi.yupicture.application.service.SpaceApplicationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.util.DigestUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/picture")
@Slf4j
public class PictureController {

    // 引入UserService
    @Resource
    private UserApplicationService userApplicationService;

    // 引入PictureService
    @Resource
    private PictureApplicationService pictureApplicationService;

    // 引入Redis
    @Resource
    private StringRedisTemplate  stringRedisTemplate;

    // 使用本地缓存Caffeine
    private final Cache<String, String> LOCAL_CACHE = Caffeine.newBuilder()
            .initialCapacity(1024) // 分配一个初始容量
            .maximumSize(10_000L) // 最大10000条
            .expireAfterWrite(Duration.ofMinutes(5)) // 写缓存之后的过期时间（5分钟）
            .build();

    // 引入SpaceService
    @Resource
    private SpaceApplicationService spaceApplicationService;

    // 引入阿里云API
    @Resource
    private AliYunAiApi aliYunAiApi;

    // 引入SpaceUserAuthManager
    @Resource
    private SpaceUserAuthManager spaceUserAuthManager;


    /**
     * 【增】通过文件上传图片(可重新上传，因为业务层中定义文件名加了前缀，前缀一定不同)
     *
     * @param multipartFile        前端传来的文件
     * @param pictureUploadRequest 用户上传图片请求
     * @param request              登录请求
     * @return
     */
    @PostMapping("/upload")
    // 加自定义的AOP注解
    // @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    // 加入 Sa-Token 自定义的空间权限注解
    @SaSpaceCheckPermission(value = SpaceUserPermissionConstant.PICTURE_UPLOAD)
    public BaseResponse<PictureVO> uploadPicture(@RequestPart("file") MultipartFile multipartFile,
                                                 PictureUploadRequest pictureUploadRequest,
                                                 HttpServletRequest request) {
        // 1.获取登录用户
	    User loginUser = userApplicationService.getLoginUser(request);

        // 2.调用pictureService的上传图片方法
        PictureVO pictureVO = pictureApplicationService.uploadPicture(multipartFile, pictureUploadRequest, loginUser);

        // 3.返回给前端的图片信息
        return ResultUtils.success(pictureVO);
    }


    /**
     * 【增】通过URL上传图片(可重新上传，因为业务层中定义文件名加了前缀，前缀一定不同)
     *
     * @param pictureUploadRequest 用户上传图片请求
     * @param request              登录请求
     * @return
     */
    @PostMapping("/upload/url")
    // @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    @SaSpaceCheckPermission(value = SpaceUserPermissionConstant.PICTURE_UPLOAD)
    public BaseResponse<PictureVO> uploadPictureByUrl(@RequestBody PictureUploadRequest pictureUploadRequest, HttpServletRequest request) {
        // 1.获取登录用户
	    User loginUser = userApplicationService.getLoginUser(request);

        // 2.获取文件的url
        String fileUrl = pictureUploadRequest.getFileUrl();

        // 3.调用pictureService的上传图片方法
        PictureVO pictureVO = pictureApplicationService.uploadPicture(fileUrl, pictureUploadRequest, loginUser);

        // 4.返回给前端的图片信息
        return ResultUtils.success(pictureVO);
    }


    /**
     * 【删】删除图片
     * @param deleteRequest 删除的通用请求，使用id删除
     * @return
     */
    @PostMapping("/delete")
    //  @AuthCheck(mustRole = UserConstant.ADMIN_ROLE) 删除图片是本人和管理员均可，不要加AOP切面
    @SaSpaceCheckPermission(value = SpaceUserPermissionConstant.PICTURE_DELETE)
    public BaseResponse<Boolean> deletePic(@RequestBody DeleteRequest deleteRequest, HttpServletRequest request) {
        // 1.校验
        ThrowUtils.throwIf(deleteRequest == null || deleteRequest.getId() <= 0, ErrorCode.PARAMS_ERROR);

        // 2.判断用户是否可以删除图片
          // 获取登录用户信息
	    User loginUser = userApplicationService.getLoginUser(request);
          // 调用deletePicture方法
        pictureApplicationService.deletePicture(deleteRequest.getId(), loginUser);

        return ResultUtils.success(true);
    }


    /**
     * 【改-管理员编辑图片信息】修改图片信息，管理员可以修改全部的图片信息，普通用户也不能更新自己的
     * @param pictureUpdateRequest 图片修改请求
     * @param request 登录用户
     * @return 经过VO封装后的pictureVO
     */
    @PostMapping("/update")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> updatePicture(@RequestBody PictureUpdateRequest pictureUpdateRequest, HttpServletRequest request) {
        // 1.校验
        if (pictureUpdateRequest == null || pictureUpdateRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        // 2.【DDD】调用PictureAssembler实现实体类和DTO类的转换
        Picture picture = PictureAssembler.toPictureEntity(pictureUpdateRequest);

        // 3.数据校验
          // 可以直接调用抽象类：validPicture 校验方法
        pictureApplicationService.validPicture(picture);

        // 4.判断图片是否存在
        Long id = pictureUpdateRequest.getId();
        Picture oldPicture = pictureApplicationService.getById(id);
        ThrowUtils.throwIf(oldPicture == null, ErrorCode.NOT_FOUND_ERROR);
	    User loginUser = userApplicationService.getLoginUser(request);
        // 补充审核参数 - 调用fillReviewParams方法
        pictureApplicationService.fillReviewParams(picture, loginUser);

        // 5.最后操作数据库，更新数据
        boolean result = pictureApplicationService.updateById(picture);
        ThrowUtils.throwIf(!result, ErrorCode.PARAMS_ERROR);
        return ResultUtils.success(true);
    }


    /**
     * 【改-修改图片信息】 普通用户通过图片id修改图片信息
     * @param pictureEditRequest 图片编辑请求
     * @param request 登录用户
     * @return
     */
    @PostMapping("/edit")
    @SaSpaceCheckPermission(value = SpaceUserPermissionConstant.PICTURE_EDIT)
    public BaseResponse<Boolean> editPicture(@RequestBody PictureEditRequest pictureEditRequest, HttpServletRequest request) {
        // 1.校验 - 检查图片编辑请求和其中的图片id是否存在
        if (pictureEditRequest == null || pictureEditRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
          // 获取登录用户，并确保要编辑的图片真的存在(用id在修改图片请求中获取)
	    User loginUser = userApplicationService.getLoginUser(request);

        // 【DDD】调用Assembler方法转换实体类和DTO类
        Picture pictureEntity = PictureAssembler.toPictureEntity(pictureEditRequest);

        // 2.调用pictureService的editPicture方法
        pictureApplicationService.editPicture(pictureEntity, loginUser);

        return ResultUtils.success(true);
    }


    /**
     * 【查】根据id获取图片(仅管理员可用)
     * @param id 图片id
     * @param request 登录用户
     * @return
     */
    @GetMapping("/get")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Picture> getPictureById(long id, HttpServletRequest request) {
        // 1.校验
        ThrowUtils.throwIf(id <= 0, ErrorCode.PARAMS_ERROR);
        // 2.查询数据库 -> 根据id获取图片
        Picture picture = pictureApplicationService.getById(id);
        ThrowUtils.throwIf(picture == null, ErrorCode.NOT_FOUND_ERROR);

        // 3.空间权限校验
        Long spaceId = picture.getSpaceId();
        if (spaceId != null) {
	        User loginUser = userApplicationService.getLoginUser(request);
            // 因为使用了Sa-Token的 @SaSpaceCheckPermission注解，因此手动校验就可以不用了。
            // pictureApplicationService.checkPictureAuth(loginUser, picture);
        }

        // 4.如果查找到了，获取封装类
        return ResultUtils.success(picture);
    }


    /**
     * 【查】根据id获取图片(封装VO类)
     * 不使用Sa-Token注解是因为Sa-Token要求用户必须登录，但是首页应该是不登录也能访问，因此不用这个注解；使用编程式注解
     * @param id
     * @param request
     * @return
     */
    @GetMapping("/get/vo")
    // @SaSpaceCheckPermission(value = SpaceUserPermissionConstant.PICTURE_VIEW)
    public BaseResponse<PictureVO> getPictureVOById(long id, HttpServletRequest request) {
        // 1.校验参数
        ThrowUtils.throwIf(id <= 0, ErrorCode.PARAMS_ERROR);
        // 2.查询数据库
        Picture picture = pictureApplicationService.getById(id);
        ThrowUtils.throwIf(picture == null, ErrorCode.NOT_FOUND_ERROR);

        // 3.【新增】空间权限校验
        Long spaceId = picture.getSpaceId();
        Space space = null;
        if (spaceId != null) {
            // 私有图库，判断是否是该图库管理员
            boolean hasPermission = StpKit.SPACE.hasPermission(SpaceUserPermissionConstant.PICTURE_VIEW);
            ThrowUtils.throwIf(!hasPermission, ErrorCode.NO_AUTH_ERROR);
	        User loginUser = userApplicationService.getLoginUser(request);
            // 不使用了，已经改为上面的StpKit编程式注解

            // 调用PictureService的checkPictureAuth方法
            // pictureApplicationService.checkPictureAuth(loginUser, picture);

            // 拿到space后，调用SpaceUserAuthManager的getPermissionList()方法
            space = spaceApplicationService.getById(spaceId);
            ThrowUtils.throwIf(space == null, ErrorCode.NOT_FOUND_ERROR, "空间不存在");
        }
	    User loginUser = userApplicationService.getLoginUser(request);
        List<String> permissionList = spaceUserAuthManager.getPermissionList(space, loginUser);
        PictureVO pictureVO = pictureApplicationService.getPictureVO(picture, request);
        pictureVO.setPermissionList(permissionList);

        // 4.如果查找到了，获取封装VO类
        return ResultUtils.success(pictureApplicationService.getPictureVO(picture, request));
    }


    /**
     * 【分页查询】分页获取图片列表（仅管理员）
     * @param pictureQueryRequest 图片分页请求
     * @return 分页后的picturePage
     */
    @PostMapping("/list/page")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Page<Picture>> listPictureByPage(@RequestBody PictureQueryRequest pictureQueryRequest) {
        // 1.先获取当前页和每页最大列数 -> 从PageRequest中获取的
        long current = pictureQueryRequest.getCurrent();
        long size = pictureQueryRequest.getPageSize();

        // 2.限制爬虫 -> 获取页数请求大于每页20列就报错
        ThrowUtils.throwIf(size > 20, ErrorCode.PARAMS_ERROR);

        // 3.查询数据库
          // 是否为系统自带的page方法，前面是page，后面是存放到page的数据？
        Page<Picture> picturePage = pictureApplicationService.page(new Page<>(current, size), pictureApplicationService.getQueryWrapper(pictureQueryRequest));
          // 将分页功能的当前页数、每页显示数量
        Page<Picture> resultPage = new Page<>(current, size, picturePage.getTotal());
        resultPage.setRecords(picturePage.getRecords());
        // 4.返回分页后的page
        return ResultUtils.success(resultPage);
    }


    /**
     * 【分页查询】分页获取图片的列表(封装VO类，只给普通用户看到)
     * @param pictureQueryRequest 图片分页请求
     * @param request 登录用户
     * @return 封装VO的分页数据
     */
    @PostMapping("/list/page/vo")
    // @SaSpaceCheckPermission(value = SpaceUserPermissionConstant.PICTURE_VIEW)
    public BaseResponse<Page<PictureVO>> listPictureVOByPage(@RequestBody PictureQueryRequest pictureQueryRequest, HttpServletRequest request) {
        // 0.参数校验
        ThrowUtils.throwIf(pictureQueryRequest == null, ErrorCode.PARAMS_ERROR);
        
        // 1.先获取当前页和每页最大列数 -> 从PageRequest中获取的
        long current = pictureQueryRequest.getCurrent();
        long size = pictureQueryRequest.getPageSize();

        // 2.限制爬虫
        ThrowUtils.throwIf(size > 20, ErrorCode.PARAMS_ERROR);

        // 3.空间权限校验
        Long spaceId = pictureQueryRequest.getSpaceId();
        if (spaceId == null) {
            // 公开图库：普通用户默认只能看到审核通过的数据
            pictureQueryRequest.setReviewStatus(PictureReviewStatusEnum.PASS.getValue());
            pictureQueryRequest.setNullSpaceId(true); // 不传spaceId,所以只能查到公开图库
        } else {
            // 私有空间
            boolean hasPermission = StpKit.SPACE.hasPermission(SpaceUserPermissionConstant.PICTURE_VIEW);
            ThrowUtils.throwIf(!hasPermission, ErrorCode.NO_AUTH_ERROR);
            // 已改为上面的StpKit的编程式注解
            /*User loginUser = userApplicationService.getLoginUser(request);
            Long loginUserId = loginUser.getId(); // 获取登录用户id
            Space space = spaceApplicationService.getById(spaceId);
            ThrowUtils.throwIf(space == null,ErrorCode.NOT_FOUND_ERROR, "空间不存在");
            if (!loginUserId.equals(space.getUserId()) && !userApplicationService.isAdmin(loginUser)) {
                throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "没有空间权限");
            }*/
        }

        // 4.查询数据库
        Page<Picture> picturePage = pictureApplicationService.page(new Page<>(current, size), pictureApplicationService.getQueryWrapper(pictureQueryRequest));

        // 5.获取VO封装类
        return ResultUtils.success(pictureApplicationService.getPictureVOPage(picturePage, request));
    }


    /**
     * 【分页查询】分页获取图片的列表(封装VO类，只给普通用户看到) -> 分级缓存(本地缓存 + Redis分布式缓存)
     * @param pictureQueryRequest 图片分页请求
     * @param request 登录用户
     * @return 封装VO的分页数据
     */
    @Deprecated  // @Deprecated注解 是标记过时接口，表示这个接口不用了
    @PostMapping("/list/page/vo/cache")
    public BaseResponse<Page<PictureVO>> listPictureVOByPageWithCache(@RequestBody PictureQueryRequest pictureQueryRequest, HttpServletRequest request) {
        // 1.先获取当前页和每页最大列数 -> 从PageRequest中获取的
        long current = pictureQueryRequest.getCurrent();
        long size = pictureQueryRequest.getPageSize();

        // 2.限制爬虫
        ThrowUtils.throwIf(size > 20, ErrorCode.PARAMS_ERROR);

        // 3.普通用户默认只能看到审核通过的数据
        pictureQueryRequest.setReviewStatus(PictureReviewStatusEnum.PASS.getValue());

        // 【重要】4.先查缓存，再查询数据库！
        // 4.1 构建缓存的key -> 把查询请求通过JSONUtil转为JSON格式
        String queryCondition = JSONUtil.toJsonStr(pictureQueryRequest);
        // 使用DigestUtils把转为的JSON字符串使用MD5加密 -> 获取hashKey
        String hashKey = DigestUtils.md5DigestAsHex(queryCondition.getBytes());
        // 最后，构建Redis的key -> 项目名 + 方法名 + hashKey
        String cacheKey = String.format("yupicture:listPictureVOByPage:%s", hashKey);

        // 4.2 先从本地缓存中查询
        String cachedValue = LOCAL_CACHE.getIfPresent(cacheKey);
        if (cachedValue != null) {
            // 如果缓存命中，缓存结果
            Page<PictureVO> cachePage = JSONUtil.toBean(cachedValue, Page.class);
            return ResultUtils.success(cachePage);
        }

        // 4.3 本地缓存未命中！查询Redis分布式缓存
        // 先拿到Redis的值，从获取的值中拿到需要的redisKey
        ValueOperations<String, String> opsForValue = stringRedisTemplate.opsForValue();
        cachedValue = opsForValue.get(cacheKey);
        if (cachedValue != null) {
            // 缓存命中了！需要更新本地缓存，返回结果
            // 从缓存中取出结果，需要先反序列化，把cachedValue转为Page对象
            LOCAL_CACHE.put(cacheKey, cachedValue);
            Page<PictureVO> cachedPage = JSONUtil.toBean(cachedValue, Page.class);
            return ResultUtils.success(cachedPage);
        }

        // 5.如果Redis未命中结果，就查询数据库
        Page<Picture> picturePage = pictureApplicationService.page(new Page<>(current, size), pictureApplicationService.getQueryWrapper(pictureQueryRequest));
        // 把查到的图片分页结果经过VO封装
        Page<PictureVO> pictureVOPage = pictureApplicationService.getPictureVOPage(picturePage, request);
        // 把在数据库中查到的结果写入Redis缓存，方便下次查询
        // 5.1 更新Redis缓存，把VO封装结果通过JSON工具类序列化，存入cacheValue
        String cacheValue = JSONUtil.toJsonStr(pictureVOPage);
        // 【※】设置缓存的过期时间:5 - 10分钟（目的是避免 缓存雪崩:多个缓存同一时间集体失效，加剧数据库压力。解决方法：过期时间避免同一时间）
        int cacheExpireTime = 300 + RandomUtil.randomInt(0, 300); // 300s + (0,300)s 的过期时间
        // 最后，设置缓存的key、Value和过期时间
        opsForValue.set(cacheKey, cacheValue, cacheExpireTime, TimeUnit.SECONDS);
        // 5.2 更新本地缓存
        LOCAL_CACHE.put(cacheKey, cacheValue);

        // 6.获取VO封装类
        return ResultUtils.success(pictureVOPage);
    }


    /**
     * 【分页查询】分页获取图片的列表(封装VO类，只给普通用户看到) -> 有Redis缓存
     * @param pictureQueryRequest 图片分页请求
     * @param request 登录用户
     * @return 封装VO的分页数据
     */
    @PostMapping("/list/page/vo/cache/redis")
    public BaseResponse<Page<PictureVO>> listPictureVOByPageWithRedisCache(@RequestBody PictureQueryRequest pictureQueryRequest, HttpServletRequest request) {
        // 1.先获取当前页和每页最大列数 -> 从PageRequest中获取的
        long current = pictureQueryRequest.getCurrent();
        long size = pictureQueryRequest.getPageSize();

        // 2.限制爬虫
        ThrowUtils.throwIf(size > 20, ErrorCode.PARAMS_ERROR);

        // 3.普通用户默认只能看到审核通过的数据
        pictureQueryRequest.setReviewStatus(PictureReviewStatusEnum.PASS.getValue());

        // 【重要】4.先查缓存，再查询数据库！
          // 4.1 构建缓存的key -> 把查询请求通过JSONUtil转为JSON格式
        String queryCondition = JSONUtil.toJsonStr(pictureQueryRequest);
          // 使用DigestUtils把转为的JSON字符串使用MD5加密 -> 获取hashKey
        String hashKey = DigestUtils.md5DigestAsHex(queryCondition.getBytes());
          // 最后，构建Redis的key -> 项目名 + 方法名 + hashKey
        String redisKey = String.format("yupicture:listPictureVOByPage:%s", hashKey);

        // 4.2 操作Redis，从缓存中查询
          // 先拿到Redis的值，从获取的值中拿到需要的redisKey
        ValueOperations<String, String> opsForValue = stringRedisTemplate.opsForValue();
        String cachedValue = opsForValue.get(redisKey);
        if (cachedValue != null) {
            // 如果不为空，说明之前存入了缓存，所以现在缓存命中了，现在需要缓存结果
            // 从缓存中取出结果，需要先反序列化，把cachedValue转为Page对象
            Page<PictureVO> cachedPage = JSONUtil.toBean(cachedValue, Page.class);
            return ResultUtils.success(cachedPage);
        }

        // 5.如果Redis未命中结果，就查询数据库
        Page<Picture> picturePage = pictureApplicationService.page(new Page<>(current, size), pictureApplicationService.getQueryWrapper(pictureQueryRequest));
          // 把查到的图片分页结果经过VO封装
        Page<PictureVO> pictureVOPage = pictureApplicationService.getPictureVOPage(picturePage, request);
        // 把在数据库中查到的结果写入Redis缓存，方便下次查询
          // 把VO封装结果通过JSON工具类序列化，存入cacheValue
        String cacheValue = JSONUtil.toJsonStr(pictureVOPage);
        // 【※】设置缓存的过期时间:5 - 10分钟（目的是避免 缓存雪崩:多个缓存同一时间集体失效，加剧数据库压力。解决方法：过期时间避免同一时间）
        int cacheExpireTime = 300 + RandomUtil.randomInt(0, 300); // 300s + (0,300)s 的过期时间
          // 最后，设置缓存的key、Value和过期时间
        opsForValue.set(redisKey, cacheValue, cacheExpireTime, TimeUnit.SECONDS);

        // 6.获取VO封装类
        return ResultUtils.success(pictureVOPage);
    }


    /**
     * 【分页查询】分页获取图片的列表(封装VO类，只给普通用户看到) -> 有Caffeine本地缓存
     * @param pictureQueryRequest 图片分页请求
     * @param request 登录用户
     * @return 封装VO的分页数据
     */
    @PostMapping("/list/page/vo/cache/caffeine")
    public BaseResponse<Page<PictureVO>> listPictureVOByPageWithCaffeineCache(@RequestBody PictureQueryRequest pictureQueryRequest, HttpServletRequest request) {
        // 1.先获取当前页和每页最大列数 -> 从PageRequest中获取的
        long current = pictureQueryRequest.getCurrent();
        long size = pictureQueryRequest.getPageSize();

        // 2.限制爬虫
        ThrowUtils.throwIf(size > 20, ErrorCode.PARAMS_ERROR);

        // 3.普通用户默认只能看到审核通过的数据
        pictureQueryRequest.setReviewStatus(PictureReviewStatusEnum.PASS.getValue());

        // 【重要】4.先查缓存，再查询数据库！
        // 4.1 构建缓存的key -> 把查询请求通过JSONUtil转为JSON格式
        String queryCondition = JSONUtil.toJsonStr(pictureQueryRequest);
        // 使用DigestUtils把转为的JSON字符串使用MD5加密 -> 获取hashKey
        String hashKey = DigestUtils.md5DigestAsHex(queryCondition.getBytes());
        // 最后，构建Redis的key -> 项目名 + 方法名 + hashKey
        String cacheKey = String.format("listPictureVOByPage:%s", hashKey);

        // 4.2 操作本地缓存Caffeine，从缓存中查询
        String cachedValue = LOCAL_CACHE.getIfPresent(cacheKey);
        if (cachedValue != null) {
            // 如果不为空，说明之前存入了缓存，所以现在缓存命中了，现在需要缓存结果
            // 从缓存中取出结果，需要先反序列化，把cachedValue转为Page对象
            Page<PictureVO> cachedPage = JSONUtil.toBean(cachedValue, Page.class);
            return ResultUtils.success(cachedPage);
        }

        // 5.如果Redis未命中结果，就查询数据库
        Page<Picture> picturePage = pictureApplicationService.page(new Page<>(current, size), pictureApplicationService.getQueryWrapper(pictureQueryRequest));
        // 把查到的图片分页结果经过VO封装
        Page<PictureVO> pictureVOPage = pictureApplicationService.getPictureVOPage(picturePage, request);
        // 把在数据库中查到的结果写入Redis缓存，方便下次查询
        // 把VO封装结果通过JSON工具类序列化，存入cacheValue
        String cacheValue = JSONUtil.toJsonStr(pictureVOPage);
        // 【※】设置缓存的过期时间:5 - 10分钟（目的是避免 缓存雪崩:多个缓存同一时间集体失效，加剧数据库压力。解决方法：过期时间避免同一时间）
        int cacheExpireTime = 300 + RandomUtil.randomInt(0, 300); // 300s + (0,300)s 的过期时间
        // 写入本地缓存Caffeine
        LOCAL_CACHE.put(cacheKey, cacheValue);

        // 6.获取VO封装类
        return ResultUtils.success(pictureVOPage);
    }


    /**
     * 主页显示标签的初始化
     * @return
     */
    @GetMapping("/tag_category")
    public BaseResponse<PictureTagCategory> listPictureTagCategory() {
        PictureTagCategory pictureTagCategory = new PictureTagCategory();
        List<String> tagList = Arrays.asList("热门","搞笑","生活","高清","艺术","校园","背景","简历","创意");
        List<String> categoryList = Arrays.asList("模版","电商","表情包","素材","海报");
        pictureTagCategory.setTagList(tagList);
        pictureTagCategory.setCategoryList(categoryList);
        return ResultUtils.success(pictureTagCategory);
    }


    /**
     * 审核图片(仅管理员可用)
     *
     * @param pictureReviewRequest 图片审核请求
     * @param request              登录请求
     * @return
     */
    @PostMapping("/review")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> doPictureReview(@RequestBody PictureReviewRequest pictureReviewRequest, HttpServletRequest request) {
        // 1.校验参数
        ThrowUtils.throwIf(pictureReviewRequest == null, ErrorCode.PARAMS_ERROR);
        // 2.获取登录用户 - 调用UserService
	    User loginUser = userApplicationService.getLoginUser(request);
        // 3.调用pictureService的doPictureReview方法
        pictureApplicationService.doPictureReview(pictureReviewRequest, loginUser);
        return ResultUtils.success(true);
    }


    /**
     * 批量抓取并创建图片(仅管理员)
     * @param pictureUploadByBatchRequest 图片批量抓取请求
     * @param request 登录用户
     * @return
     */
    @PostMapping("/upload/batch")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Integer> uploadPictureByBatch(@RequestBody PictureUploadByBatchRequest pictureUploadByBatchRequest, HttpServletRequest request) {
        // 1.校验参数
        ThrowUtils.throwIf(pictureUploadByBatchRequest == null, ErrorCode.PARAMS_ERROR);
        // 2.获取登录用户
	    User loginUser = userApplicationService.getLoginUser(request);
        // 3.调用pictureService的uploadPictureByBatch方法
        Integer uploadCount = pictureApplicationService.uploadPictureByBatch(pictureUploadByBatchRequest, loginUser);
        return ResultUtils.success(uploadCount);
    }


    /**
     * 以图搜图
     *
     * @param searchPictureByPictureRequest 以图搜图请求
     * @return
     */
    @PostMapping("/search/picture")
    public BaseResponse<List<ImageSearchResult>> searchPictureByPicture(@RequestBody SearchPictureByPictureRequest searchPictureByPictureRequest) {
        ThrowUtils.throwIf(searchPictureByPictureRequest == null, ErrorCode.PARAMS_ERROR);
        // 1.获取图片的id
        Long pictureId = searchPictureByPictureRequest.getPictureId();
        ThrowUtils.throwIf(pictureId == null || pictureId <= 0, ErrorCode.PARAMS_ERROR);
        // 2.根据查到的id获取图片
        Picture picture = pictureApplicationService.getById(pictureId);
        ThrowUtils.throwIf(picture == null, ErrorCode.NOT_FOUND_ERROR);
        // 3.调用门面接口ImageSearchApiFacade
        List<ImageSearchResult> resultList = ImageSearchApiFacade.searchImage(picture.getUrl());
        return ResultUtils.success(resultList);
    }


    /**
     * 根据图片主色调查找图片
     *
     * @param searchPictureByColorRequest
     * @return
     */
    @PostMapping("/search/color")
    @SaSpaceCheckPermission(value = SpaceUserPermissionConstant.PICTURE_VIEW)
    public BaseResponse<List<PictureVO>> searchPictureByColor(@RequestBody SearchPictureByColorRequest searchPictureByColorRequest, HttpServletRequest request) {
        ThrowUtils.throwIf(searchPictureByColorRequest == null, ErrorCode.PARAMS_ERROR);
        // 1.获取请求中的全部图片属性
        String picColor = searchPictureByColorRequest.getPicColor();
        Long spaceId = searchPictureByColorRequest.getSpaceId();
        // 2.获取登录用户
	    User loginUser = userApplicationService.getLoginUser(request);
        // 3.根据3个属性拿到相应返回值
        List<PictureVO> pictureVOList = pictureApplicationService.searchPictureByColor(spaceId, picColor, loginUser);
        return ResultUtils.success(pictureVOList);
    }


    /**
     * 批量编辑图片
     * @param pictureEditByBatchRequest
     * @param request
     * @return
     */
    @PostMapping("/edit/batch")
    @SaSpaceCheckPermission(value = SpaceUserPermissionConstant.PICTURE_EDIT)
    public BaseResponse<Boolean> editPictureByBatch(@RequestBody PictureEditByBatchRequest pictureEditByBatchRequest, HttpServletRequest request) {
        ThrowUtils.throwIf(pictureEditByBatchRequest == null, ErrorCode.PARAMS_ERROR);
        // 1.获取登录用户
	    User loginUser = userApplicationService.getLoginUser(request);
        // 2.调用Service层的批量编辑图片函数
        pictureApplicationService.editPictureByBatch(pictureEditByBatchRequest, loginUser);
        // 3.返回boolean值
        return ResultUtils.success(true);
    }


    /**
     * 创建AI扩图任务
     * @param createPictureOutPaintingTaskRequest
     * @param request
     * @return
     */
    @PostMapping("/out_painting/create_task")
    @SaSpaceCheckPermission(value = SpaceUserPermissionConstant.PICTURE_EDIT)
    public BaseResponse<CreateOutPaintingTaskResponse> createPictureOutPaintingTask(@RequestBody CreatePictureOutPaintingTaskRequest createPictureOutPaintingTaskRequest,
                                                                                    HttpServletRequest request) {
        if (createPictureOutPaintingTaskRequest == null || createPictureOutPaintingTaskRequest.getPictureId() == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        // ThrowUtils.throwIf(createPictureOutPaintingTaskRequest == null, ErrorCode.PARAMS_ERROR);
	    User loginUser = userApplicationService.getLoginUser(request);
        // 执行AI扩图任务
        CreateOutPaintingTaskResponse response = pictureApplicationService.createPictureOutPaintingTask(createPictureOutPaintingTaskRequest, loginUser);
        return ResultUtils.success(response);
    }


    /**
     * 查询AI扩图任务
     * @param taskId
     * @return
     */
    @GetMapping("/out_painting/get_task")
    public BaseResponse<GetOutPaintingTaskResponse> getPictureOutPaintingTask(String taskId) {
        ThrowUtils.throwIf(StrUtil.isBlank(taskId), ErrorCode.PARAMS_ERROR);
        GetOutPaintingTaskResponse task = aliYunAiApi.getOutPaintingTask(taskId);
        return ResultUtils.success(task);
    }
}
