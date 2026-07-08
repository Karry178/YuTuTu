package com.yupi.yupicture.domain.user.entity;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.annotation.*;

import java.io.Serializable;
import java.util.Date;

import com.yupi.yupicture.domain.user.valueobject.UserRoleEnum;
import com.yupi.yupicture.infrastructure.exception.BusinessException;
import com.yupi.yupicture.infrastructure.exception.ErrorCode;
import lombok.Data;

/**
 * 用户
 *
 * @TableName user
 */
@TableName(value = "user")
@Data
public class User implements Serializable {
    /**
     * id
     *
     * @ TableId(type = IdType.AUTO) 作用是 让id根据1、2、3...自动生成
     * @ TableId(type = IdType.ASSIGN_ID) 作用是 让MyBatis自动生成较长的Id
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 账号
     */
    private String userAccount;

    /**
     * 密码
     */
    private String userPassword;

    /**
     * 用户昵称
     */
    private String userName;

    /**
     * 用户头像
     */
    private String userAvatar;

    /**
     * 用户简介
     */
    private String userProfile;

    /**
     * 用户角色:user/admin
     */
    private String userRole;

    /**
     * 编辑时间
     */
    private Date editTime;

    /**
     * 创建时间
     */
    private Date createTime;

    /**
     * 更新时间
     */
    private Date updateTime;

    /**
     * 是否删除(逻辑删除)
     * 使用@TableLogic目的是注明逻辑删除字段
     */
    @TableLogic
    private Integer isDelete;

    /**
     * 加上 @ TableField(exist = false) 作用是
     */
    @TableField(exist = false)
    private static final long serialVersionUID = 1L;


    /**
     * 校验用户注册 【DDD】-> 从UserApplicationServiceImpl的userRegister方法中转出来的
     *
     * @param userAccount
     * @param userPassword
     * @param checkPassword
     */
    public static void validUserRegister(String userAccount, String userPassword, String checkPassword) {
        // 1.校验参数 -> 【DDD】纯业务逻辑，按标准DDD驱动设计需要拆分到实体类中 -> 下沉到用户领域的entity中，使用充血模型
        // 可以使用Hutool工具类的hasBlank判断
        if (StrUtil.hasBlank(userAccount, userPassword, checkPassword)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "参数为空");
        }
        if (userAccount.length() < 4) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "用户账号过短");
        }
        if (userPassword.length() < 8 || checkPassword.length() < 8) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "用户密码过短");
        }
        if (!userPassword.equals(checkPassword)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "两次输入的密码不一致");
        }
    }


    /**
     * 校验用户登录【DDD】-> 从UserApplicationServiceImpl的userLogin方法中转出来的
     *
     * @param userAccount
     * @param userPassword
     */
    public static void validUserLogin(String userAccount, String userPassword) {
        if (StrUtil.hasBlank(userAccount, userPassword)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "参数为空");
        }
        if (userAccount.length() < 4) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "用户账号错误");
        }
        if (userPassword.length() < 8) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "用户密码错误");
        }
    }


    /**
     * 通用方法 - 判断用户是否为管理员
     * -> 【DDD】因为逻辑清晰，就是对实体类User进行判断，直接下沉到实体类中
     *
     * @param user 当前用户
     * @return
     */
    public boolean isAdmin() {
        // 判断当前角色是否为管理员
        return UserRoleEnum.ADMIN.getValue().equals(this.getUserRole());
    }
}