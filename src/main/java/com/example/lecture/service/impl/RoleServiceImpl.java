package com.example.lecture.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.lecture.entity.Role;
import com.example.lecture.mapper.RoleMapper;
import com.example.lecture.mapper.UserRoleMapper;
import com.example.lecture.service.RoleService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 角色Service实现类
 */
@Service
public class RoleServiceImpl extends ServiceImpl<RoleMapper, Role> implements RoleService {

    private final UserRoleMapper userRoleMapper;

    public RoleServiceImpl(UserRoleMapper userRoleMapper) {
        this.userRoleMapper = userRoleMapper;
    }

    @Override
    public List<Role> getRolesByUserId(Long userId) {
        // 查询用户角色ID列表
        List<Long> roleIds = userRoleMapper.selectRoleIdsByUserId(userId);
        if (roleIds.isEmpty()) {
            return List.of();
        }

        // 查询角色列表
        return listByIds(roleIds);
    }
}
