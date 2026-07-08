package com.yupi.yupicture.application.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.yupi.yupicture.application.service.SpaceApplicationService;
import com.yupi.yupicture.domain.space.service.SpaceDomainService;
import com.yupi.yupicture.infrastructure.exception.BusinessException;
import com.yupi.yupicture.infrastructure.exception.ErrorCode;
import com.yupi.yupicture.infrastructure.exception.ThrowUtils;
// import com.yupi.yupicturebackend.manager.sharding.DynamicShardingManager;
import com.yupi.yupicture.interfaces.dto.space.SpaceAddRequest;
import com.yupi.yupicture.interfaces.dto.space.SpaceLevel;
import com.yupi.yupicture.interfaces.dto.space.SpaceQueryRequest;
import com.yupi.yupicture.domain.space.entity.Space;
import com.yupi.yupicture.domain.space.entity.SpaceUser;
import com.yupi.yupicture.domain.user.entity.User;
import com.yupi.yupicture.domain.space.valueobject.SpaceLevelEnum;
import com.yupi.yupicture.domain.space.valueobject.SpaceRoleEnum;
import com.yupi.yupicture.domain.space.valueobject.SpaceTypeEnum;
import com.yupi.yupicture.interfaces.dto.space.SpaceUpdateRequest;
import com.yupi.yupicture.interfaces.vo.space.SpaceVO;
import com.yupi.yupicture.interfaces.vo.user.UserVO;
import com.yupi.yupicture.infrastructure.mapper.SpaceMapper;
import com.yupi.yupicture.application.service.SpaceUserApplicationService;
import com.yupi.yupicture.application.service.UserApplicationService;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.util.*;
import java.util.stream.Collectors;

/**
 * @author 17832
 * @description 针对表【space(空间)】的数据库操作Service实现
 * @createDate 2025-11-21 11:34:16
 */
@Service
public class SpaceApplicationServiceImpl extends ServiceImpl<SpaceMapper, Space>
        implements SpaceApplicationService {

    // 引入UserService
    @Resource
    private UserApplicationService userApplicationService;

    // 使用编程式事务，而非声明式事务
    @Resource
    private TransactionTemplate transactionTemplate;

    // 引入SpaceUserService
    @Resource
    private SpaceUserApplicationService spaceUserApplicationService;

    // 【DDD】引入对应领域服务
    @Resource
    private SpaceDomainService spaceDomainService;

    // 【可选】引入动态分表管理器 （注释掉，关闭分库分表，方便部署！）
    /*@Resource
    @Lazy
    private DynamicShardingManager dynamicShardingManager;*/


    /**
     * 创建空间
     * @param spaceAddRequest
     * @param loginUser
     * @return
     */
    @Override
    // 打一个声明式事务注解，极端情况下：只有锁释放后才给提交事务，容易造成下一个事务也创建好了，上一个还没提交，造成重复
    // @Transactional
    public long addSpace(SpaceAddRequest spaceAddRequest, User loginUser) {
        // 1.填充参数默认值
          // 先把DTO转为实体类
        Space space = new Space();
        BeanUtils.copyProperties(spaceAddRequest, space);
        if (StrUtil.isBlank(space.getSpaceName())) {
            space.setSpaceName("默认空间");
        }
        // 如果spaceLevel、spaceType为空，则设置默认值
        if (space.getSpaceLevel() == null) {
            space.setSpaceLevel(SpaceLevelEnum.COMMON.getValue());
        }
        if (space.getSpaceType() == null) {
            space.setSpaceType(SpaceTypeEnum.PRIVATE.getValue());
        }

          // 填充容量和大小
        this.fillSpaceBySpaceLevel(space);

        // 2.校验参数
          // 【DDD】调用validSpace方法,从应用服务中调用 改为 从实体类中调用（因为validSpace方法下沉到实体类中了）
        space.validSpace(true);
        // 3.校验权限，非管理员只能创建普通级别的空间
        Long userId = loginUser.getId();
          // 给space填充userId
        space.setUserId(userId);
          // 校验权限
	    if (SpaceLevelEnum.COMMON.getValue() != space.getSpaceLevel() && !loginUser.isAdmin()) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "你没权限创建指定级别的空间");
        }

        // 4.控制同一用户只能创建一个私有空间&团队空间：每个用户一把锁
          // 根据userId生成一个锁，Java8后有一个字符串常量池的概念：相同的字符串有一个固定的相同的存储空间；为了保证锁对象是同一把锁(使用的同样的存储空间)，加上intern()
        String lock = String.valueOf(userId).intern();
        synchronized (lock) {
            // 把业务封装到事务中:使用编程事务
            Long newSpaceId = transactionTemplate.execute(status -> {
                // 判断是否已有空间，使用MyBatis-Plus提供的LambdaQuery
                boolean exists = this.lambdaQuery()
                        // 查询space表中有无对应的userId创建的空间
                        .eq(Space::getUserId, userId)
                        // 查询space表中有无对应空间类型，通过space中的spaceType字段查询
                        .eq(Space::getSpaceType, space.getSpaceType())
                        .exists();
                // 如果已有空间，不能再创建
                ThrowUtils.throwIf(exists, ErrorCode.OPERATION_ERROR, "每个用户每类空间只能创建一个");
                // 否则可以创建
                boolean result = this.save(space);
                ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR, "保存空间失败");

                // 【团队空间】创建成功后，若为团队空间，关联新增团队成员记录
                if (SpaceTypeEnum.TEAM.getValue() == space.getSpaceType()) {
                    SpaceUser spaceUser = new SpaceUser();
                    // 给新的spaceUser赋值
                    spaceUser.setSpaceId(space.getId());
                    spaceUser.setUserId(userId);
                    spaceUser.setSpaceRole(SpaceRoleEnum.ADMIN.getValue());
                    // 调用spaceUserService的save方法保存
                    result = spaceUserApplicationService.save(spaceUser);
                    ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR, "创建团队成员记录失败");
                }

                // 【可选】创建分表（仅对团队空间生效）
                // dynamicShardingManager.createSpacePictureTable(space);

                // 成功的话，返回新写入的id
                return space.getId();
            });
            return Optional.ofNullable(newSpaceId).orElse(-1L);
        }
    }


    /**
     * 获取空间包装类(单条)
     *
     * @param space   空间
     * @param request 登录用户
     * @return
     */
    @Override
    public SpaceVO getSpaceVO(Space space, HttpServletRequest request) {
        // 1.调用方法：objToVo 对象转为封装类
        SpaceVO spaceVO = SpaceVO.objToVo(space);

        // 2.关联查询用户信息
        Long userId = space.getUserId();
        if (userId != null && userId > 0) {
            // 调用userService根据userId获取用户user，再根据查到的user获取脱敏后的用户信息
	        User user = userApplicationService.getById(userId);
	        UserVO userVO = userApplicationService.getUserVO(user);
            // 最后把查到的userVO设置到spaceVO中，返回spaceVO
            spaceVO.setUser(userVO);
        }
        return spaceVO;
    }


    /**
     * 获取空间包装类（分页）
     *
     * @param spacePage
     * @param request
     * @return
     */
    @Override
    public Page<SpaceVO> getSpaceVOPage(Page<Space> spacePage, HttpServletRequest request) {
        // 先获取空间分页的记录，拿到分页列表
        List<Space> spaceList = spacePage.getRecords();
        // 新建一个空间的VO分页对象，传入必要参数
        Page<SpaceVO> spaceVOPage = new Page<>();
        List<SpaceVO> records = spaceVOPage.getRecords();
        long total = spaceVOPage.getTotal();
        long size = spaceVOPage.getSize();
        long current = spaceVOPage.getCurrent();
        // 如果分页列表为空，直接返回分页列表
        if (CollUtil.isEmpty(spaceList)) {
            return spaceVOPage;
        }

        // 对象列表 => 封装对象列表：每一次都把实体类转为VO类，获取spaceVOList
        List<SpaceVO> spaceVOList = spaceList.stream()
                .map(SpaceVO::objToVo)
                .collect(Collectors.toList());

        // 1.关联查询用户信息：通过stream流，先获取空间列表所有用户集合Set，然后stream流获取空间与用户id对应
        Set<Long> userIdSet = spaceList.stream().
                map(Space::getUserId)
                .collect(Collectors.toSet());
        // 从空间列表获取到的用户id集合查询数据库的多条列表，然后给用户id分组存放在Map中
	    Map<Long, List<User>> userIdUserListMap = userApplicationService.listByIds(userIdSet).stream().
                collect(Collectors.groupingBy(User::getId));

        // 2.遍历循环封装类拿到数据，填充信息
        // 从spaceVOList中根据userId匹配，找到map中哪个用户应该填充给该空间space
        spaceVOList.forEach(spaceVO -> {
            Long userId = spaceVO.getUserId();
            User user = null;
            // 再判断Map中有无userId的key，有就取出并赋值给user
            if (userIdUserListMap.containsKey(userId)) {
                user = userIdUserListMap.get(userId).get(0);
            }
            // 把对应的user转为封装类设置给space的VO对象 - 意思是通过图片看到上传人的VO信息
	        spaceVO.setUser(userApplicationService.getUserVO(user));
        });

        // 设置分页值给分页列表
        spaceVOPage.setRecords(spaceVOList);
        return spaceVOPage;
    }


    /**
     * 获取查询对象
     * -> 【DDD】未调用其余服务，直接下沉到领域服务中
     *
     * @param spaceQueryRequest 空间查询请求
     * @return
     */
    @Override
    public QueryWrapper<Space> getQueryWrapper(SpaceQueryRequest spaceQueryRequest) {
        // 调用领域服务 SpaceDomainService对应方法
        return spaceDomainService.getQueryWrapper(spaceQueryRequest);
    }


    /**
     * 根据space对象当前的空间级别 给其填充 当前的最大容量和最大条数
     * -> 【DDD】直接下沉到领域服务
     *
     * @param space
     */
    @Override
    public void fillSpaceBySpaceLevel(Space space) {
        // 【DDD】调用领域服务
        spaceDomainService.fillSpaceBySpaceLevel(space);
    }


    /**
     * 校验空间权限
     * -> 【DDD】直接下沉到领域服务
     *
     * @param loginUser
     * @param space
     */
    @Override
    public void checkSpaceAuth(User loginUser, Space space) {
        // 【DDD】调用领域服务
        spaceDomainService.checkSpaceAuth(loginUser, space);
    }


    @Override
    public boolean updateSpace(SpaceUpdateRequest spaceUpdateRequest, Space space) {
        // 1.自动填充数据，调用spaceService的fillSpaceBySpaceLevel方法
        spaceDomainService.fillSpaceBySpaceLevel(space);

        // 2.数据校验
        // 调用validSpace方法, 且 非创建 操作，第二个参数为false -> 【DDD】调用Space实体类的validSpace方法
        space.validSpace(false);

        // 3.判断要修改的space是否存在
        Long id = spaceUpdateRequest.getId();
        Space oldSpace = spaceDomainService.getById(id);
        ThrowUtils.throwIf(oldSpace == null, ErrorCode.NOT_FOUND_ERROR);

        // 4.最后操作数据库
	    return spaceDomainService.updateById(space);
    }


    @Override
    public List<SpaceLevel> listSpaceLevel() {
	    return Arrays.stream(SpaceLevelEnum.values())
	            .map(spaceLevelEnum -> {
	                return new SpaceLevel(
	                        spaceLevelEnum.getValue(),
	                        spaceLevelEnum.getText(),
	                        spaceLevelEnum.getMaxCount(),
	                        spaceLevelEnum.getMaxSize()
	                );
	            }).collect(Collectors.toList());
    }
}




