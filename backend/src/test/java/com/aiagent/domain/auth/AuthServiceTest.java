package com.aiagent.domain.auth;

import com.aiagent.dto.LoginRequest;
import com.aiagent.dto.LoginResponse;
import com.aiagent.dto.RegisterRequest;
import com.aiagent.entity.User;
import com.aiagent.infra.exception.BusinessException;
import com.aiagent.infra.security.JwtUtil;
import com.aiagent.mapper.UserMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * AuthService 单元测试
 *
 * 小白讲解：
 * 用 Mockito 模拟 UserMapper、PasswordEncoder、JwtUtil 三个依赖，
 * 这样不连数据库也能测试业务逻辑（注册、登录、用户名重复、密码错误）。
 *
 * 测试覆盖：
 * - 注册：成功、用户名已存在、昵称默认填充
 * - 登录：成功、用户不存在、密码错误
 * - 密码加密：确认调用了 BCrypt encode / matches
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserMapper userMapper;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtUtil jwtUtil;

    @InjectMocks
    private AuthService authService;

    @Test
    @DisplayName("register_用户名未占用_注册成功并返回token")
    void register_用户名未占用_注册成功() {
        // 模拟用户名未被占用
        when(userMapper.findByUsername("alice")).thenReturn(null);
        // 模拟密码加密
        when(passwordEncoder.encode("password123")).thenReturn("encoded-password");
        // 模拟 JWT 签发
        when(jwtUtil.generateToken(anyLong(), anyString())).thenReturn("test-token");
        // 模拟 insert 后回填 ID（MyBatis-Plus 行为）
        // 用 doAnswer 模拟 insert 把 ID 写回 user 对象
        org.mockito.Mockito.doAnswer(invocation -> {
            User u = invocation.getArgument(0);
            u.setId(1L);
            return 1;
        }).when(userMapper).insert(any(User.class));

        RegisterRequest req = new RegisterRequest();
        req.setUsername("alice");
        req.setPassword("password123");
        req.setNickname("Alice");

        LoginResponse resp = authService.register(req);

        assertThat(resp).isNotNull();
        assertThat(resp.getToken()).isEqualTo("test-token");
        assertThat(resp.getUserId()).isEqualTo(1L);
        assertThat(resp.getUsername()).isEqualTo("alice");
        assertThat(resp.getNickname()).isEqualTo("Alice");
        assertThat(resp.getTokenType()).isEqualTo("Bearer");

        // 验证密码确实被加密了
        verify(passwordEncoder, times(1)).encode("password123");
        // 验证确实插入数据库了
        verify(userMapper, times(1)).insert(any(User.class));
    }

    @Test
    @DisplayName("register_不传昵称_默认用用户名作为昵称")
    void register_不传昵称_默认用用户名() {
        when(userMapper.findByUsername("bob")).thenReturn(null);
        when(passwordEncoder.encode("password123")).thenReturn("encoded");
        when(jwtUtil.generateToken(anyLong(), anyString())).thenReturn("test-token");
        org.mockito.Mockito.doAnswer(invocation -> {
            User u = invocation.getArgument(0);
            u.setId(2L);
            return 1;
        }).when(userMapper).insert(any(User.class));

        RegisterRequest req = new RegisterRequest();
        req.setUsername("bob");
        req.setPassword("password123");
        // 不传 nickname

        LoginResponse resp = authService.register(req);

        assertThat(resp.getNickname()).isEqualTo("bob");
    }

    @Test
    @DisplayName("register_用户名已存在_抛业务异常")
    void register_用户名已存在_抛异常() {
        User existUser = new User();
        existUser.setUsername("alice");
        when(userMapper.findByUsername("alice")).thenReturn(existUser);

        RegisterRequest req = new RegisterRequest();
        req.setUsername("alice");
        req.setPassword("password123");

        assertThatThrownBy(() -> authService.register(req))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("用户名已存在");

        // 验证：因重复，不应继续执行加密和插入
        verify(passwordEncoder, never()).encode(anyString());
        verify(userMapper, never()).insert(any(User.class));
    }

    @Test
    @DisplayName("login_用户存在且密码正确_登录成功返回token")
    void login_用户存在密码正确_登录成功() {
        User user = new User();
        user.setId(10L);
        user.setUsername("alice");
        user.setPassword("encoded-password");
        user.setNickname("Alice");
        when(userMapper.findByUsername("alice")).thenReturn(user);
        when(passwordEncoder.matches("password123", "encoded-password")).thenReturn(true);
        when(jwtUtil.generateToken(anyLong(), anyString())).thenReturn("test-token");

        LoginRequest req = new LoginRequest();
        req.setUsername("alice");
        req.setPassword("password123");

        LoginResponse resp = authService.login(req);

        assertThat(resp).isNotNull();
        assertThat(resp.getToken()).isEqualTo("test-token");
        assertThat(resp.getUserId()).isEqualTo(10L);
        assertThat(resp.getUsername()).isEqualTo("alice");
        assertThat(resp.getNickname()).isEqualTo("Alice");

        // 验证密码比对确实执行了
        verify(passwordEncoder, times(1)).matches("password123", "encoded-password");
    }

    @Test
    @DisplayName("login_用户不存在_抛业务异常(401)")
    void login_用户不存在_抛异常() {
        when(userMapper.findByUsername("ghost")).thenReturn(null);

        LoginRequest req = new LoginRequest();
        req.setUsername("ghost");
        req.setPassword("password123");

        assertThatThrownBy(() -> authService.login(req))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("用户名或密码错误");

        // 验证：用户不存在时不应执行密码比对
        verify(passwordEncoder, never()).matches(anyString(), anyString());
        verify(jwtUtil, never()).generateToken(anyLong(), anyString());
    }

    @Test
    @DisplayName("login_密码错误_抛业务异常(401)")
    void login_密码错误_抛异常() {
        User user = new User();
        user.setId(10L);
        user.setUsername("alice");
        user.setPassword("encoded-password");
        when(userMapper.findByUsername("alice")).thenReturn(user);
        when(passwordEncoder.matches("wrong-password", "encoded-password")).thenReturn(false);

        LoginRequest req = new LoginRequest();
        req.setUsername("alice");
        req.setPassword("wrong-password");

        assertThatThrownBy(() -> authService.login(req))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("用户名或密码错误");

        // 密码错误时不应签发 token
        verify(jwtUtil, never()).generateToken(anyLong(), anyString());
    }
}
