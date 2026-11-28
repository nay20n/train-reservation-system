package com.train.reservation.global.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 비밀번호 암호화 도구(BCrypt)를 스프링에 등록한다.
 * 등록해두면 Service에서 PasswordEncoder 를 받아서 쓸 수 있다.
 *  - encode("1234")             → "$2a$10$..." (매번 다른 값이 나옴)
 *  - matches("1234", 암호화된값) → true / false (로그인할 때 비교)
 */
@Configuration
public class PasswordConfig {

	@Bean
	public PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}
}
