package com.aiagent.mapper;

import com.aiagent.entity.User;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户 Mapper
 *
 * 小白讲解：
 * MyBatis Plus 的 BaseMapper 已经提供了基础 CRUD 方法，
 * 这里通过 default 方法封装"根据用户名查询"的常用逻辑。
 */
@Mapper
public interface UserMapper extends BaseMapper<User> {

    /**
     * 根据用户名查询用户（登录时用）
     *
     * @param username 用户名
     * @return 用户对象，不存在返回 null
     */
    default User findByUsername(String username) {
        return selectOne(new QueryWrapper<User>().eq("username", username));
    }
}
