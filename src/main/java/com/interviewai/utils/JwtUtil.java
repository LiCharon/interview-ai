package com.interviewai.utils;

import com.interviewai.common.BusinessException;
import com.interviewai.common.ResultCode;
import com.interviewai.common.UserRole;
import io.jsonwebtoken.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * JWT 工具类 — 生成/解析/校验 Token
 */
@Component
public class JwtUtil {

    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.expiration}")
    private long expiration; // 毫秒

    /**
     * 生成 JWT Token（兼容旧调用：默认学生角色）
     *
     * @param userId   用户ID
     * @param username 用户名
     * @return JWT Token 字符串
     */
    public String generateToken(Long userId, String username) {
        return generateToken(userId, username, UserRole.STUDENT);
    }

    /**
     * 生成 JWT Token（携带业务角色）
     *
     * @param userId   用户ID
     * @param username 用户名
     * @param role     业务角色 STUDENT/MAINTAINER
     * @return JWT Token 字符串
     */
    public String generateToken(Long userId, String username, String role) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", userId);
        claims.put("username", username);
        claims.put("role", UserRole.orStudent(role));

        Date now = new Date();
        Date expireDate = new Date(now.getTime() + expiration);

        return Jwts.builder()
                .setClaims(claims)
                .setSubject(username)
                .setIssuedAt(now)
                .setExpiration(expireDate)
                .signWith(SignatureAlgorithm.HS256, secret)
                .compact();
    }

    /**
     * 从 Token 中解析 Claims
     */
    public Claims parseToken(String token) {
        return Jwts.parser()
                .setSigningKey(secret)
                .parseClaimsJws(token)
                .getBody();
    }

    /**
     * 校验 Token 是否有效，区分具体失败原因
     *
     * @throws BusinessException 区分过期、格式错误、签名失败
     */
    public void validateToken(String token) {
        try {
            parseToken(token);
        } catch (ExpiredJwtException e) {
            throw new BusinessException(ResultCode.TOKEN_INVALID, "登录已过期，请重新登录");
        } catch (MalformedJwtException | UnsupportedJwtException | IllegalArgumentException e) {
            throw new BusinessException(ResultCode.TOKEN_INVALID, "Token格式错误");
        } catch (SignatureException e) {
            throw new BusinessException(ResultCode.TOKEN_INVALID, "Token签名验证失败");
        }
    }

    /**
     * 从 Token 获取用户ID
     */
    public Long getUserId(String token) {
        Claims claims = parseToken(token);
        return claims.get("userId", Long.class);
    }

    /**
     * 从 Token 获取用户名
     */
    public String getUsername(String token) {
        Claims claims = parseToken(token);
        return claims.getSubject();
    }

    /**
     * 从 Token 获取业务角色。
     * 旧 Token 无 role claim，统一按学生处理，避免升级后强制全员重新登录。
     */
    public String getRole(String token) {
        Claims claims = parseToken(token);
        Object role = claims.get("role");
        return UserRole.orStudent(role == null ? null : role.toString());
    }
}
