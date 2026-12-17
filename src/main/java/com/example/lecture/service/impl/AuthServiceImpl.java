package com.example.lecture.service.impl;

import cn.dev33.satoken.secure.BCrypt;
import cn.dev33.satoken.stp.StpUtil;
import com.example.lecture.common.exception.ApiException;
import com.example.lecture.common.api.ResultCode;
import com.example.lecture.entity.User;
import com.example.lecture.mapper.UserMapper;
import com.example.lecture.service.AuthService;
import com.example.lecture.service.UserService;
import com.example.lecture.util.PasswordUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 认证服务实现类
 */
@Service
public class AuthServiceImpl implements AuthService {

    
    @Autowired
    private UserMapper userMapper;
    
    @Autowired
    private UserService userService;

    @Override
    public String login(String username, String password) {
        // 查询用户
        User user = userService.getByUsername(username);

        // 校验用户存在性和密码（使用PasswordUtil对称加密校验）
        if (user == null || !PasswordUtil.matches(password, user.getPassword())) {
            throw new ApiException(ResultCode.USERNAME_OR_PASSWORD_ERROR);
        }

        // 校验用户是否被删除
        if (user.getDeleted() == 1) {
            throw new ApiException(ResultCode.USER_NOT_EXIST);
        }

        // 登录成功, 生成token
        StpUtil.login(user.getId());
        return StpUtil.getTokenValue();
    }

    @Override
    @Transactional
    public void resetPassword(String email, String newPassword) {
        // 通过邮箱查询用户
        User user = userService.getByEmail(email);

        if (user == null) {
            throw new ApiException(ResultCode.EMAIL_NOT_REGISTERED);
        }

        // 校验用户是否被删除
        if (user.getDeleted() == 1) {
            throw new ApiException(ResultCode.USER_NOT_EXIST);
        }

        // 更新密码（使用PasswordUtil对称加密加密）
        user.setPassword(PasswordUtil.encode(newPassword));
        user.setUpdatedTime(LocalDateTime.now());
        userService.updateById(user);
    }
}