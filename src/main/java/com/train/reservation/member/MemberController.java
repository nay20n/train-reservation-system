package com.train.reservation.member;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.train.reservation.member.dto.LoginRequest;
import com.train.reservation.member.dto.LoginResponse;
import com.train.reservation.member.dto.SignupRequest;
import com.train.reservation.member.dto.SignupResponse;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * 회원 API (API명세 1. 회원가입, 2. 로그인)
 * 요청을 받아서 Service에 넘기고, 결과를 응답으로 돌려주기만 한다.
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class MemberController {

	private final MemberService memberService;

	/**
	 * 1. 회원가입  POST /api/members
	 * 성공 201 { "memberId": 1 }
	 */
	@PostMapping("/members")
	public ResponseEntity<SignupResponse> signup(@Valid @RequestBody SignupRequest request) {
		SignupResponse response = memberService.signup(request);
		return ResponseEntity.status(HttpStatus.CREATED).body(response);
	}

	/**
	 * 2. 로그인  POST /api/login
	 * 성공 200 { "memberId": 1, "name": "홍길동" }
	 */
	@PostMapping("/login")
	public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
		return ResponseEntity.ok(memberService.login(request));
	}
}
