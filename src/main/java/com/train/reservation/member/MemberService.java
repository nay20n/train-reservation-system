package com.train.reservation.member;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.relational.core.conversion.DbActionExecutionException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.train.reservation.global.exception.BusinessException;
import com.train.reservation.global.exception.ErrorCode;
import com.train.reservation.member.dto.LoginIdCheckResponse;
import com.train.reservation.member.dto.LoginRequest;
import com.train.reservation.member.dto.LoginResponse;
import com.train.reservation.member.dto.SignupRequest;
import com.train.reservation.member.dto.SignupResponse;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor // final 필드를 받는 생성자를 만들어줌 → 스프링이 Repository, PasswordEncoder 를 넣어줌
public class MemberService {

	private final MemberRepository memberRepository;
	private final PasswordEncoder passwordEncoder;

	/**
	 * 회원가입
	 * 1. 아이디 중복이면 409 DUPLICATE_LOGIN_ID
	 * 2. 비밀번호 암호화
	 * 3. 저장(INSERT) 후 memberId 반환
	 */
	@Transactional
	public SignupResponse signup(SignupRequest request) {
		if (memberRepository.existsByLoginId(request.loginId())) {
			throw new BusinessException(ErrorCode.DUPLICATE_LOGIN_ID);
		}

		Member member = Member.create(
				request.loginId(),
				passwordEncoder.encode(request.password()),
				request.name(),
				request.phone());

		try {
			Member saved = memberRepository.save(member);
			return new SignupResponse(saved.getMemberId());
		} catch (DbActionExecutionException e) {
			// 두 사람이 같은 아이디로 동시에 가입하면 위 중복 확인을 둘 다 통과할 수 있다.
			// 그때는 DB의 UNIQUE(login_id)가 막아주고, 그 에러도 409로 바꿔서 응답한다.
			if (e.getCause() instanceof DuplicateKeyException) {
				throw new BusinessException(ErrorCode.DUPLICATE_LOGIN_ID);
			}
			throw e;
		}
	}

	/**
	 * 아이디 중복 확인 (가입 전에 화면에서 확인용)
	 * 사용할 수 있으면 true. 비어 있으면 400 INVALID_INPUT
	 * 확인한 뒤 다른 사람이 먼저 가입할 수도 있으니, 회원가입에서도 다시 확인한다.
	 */
	@Transactional(readOnly = true)
	public LoginIdCheckResponse checkLoginId(String loginId) {
		if (loginId == null || loginId.isBlank()) {
			throw new BusinessException(ErrorCode.INVALID_INPUT);
		}
		return new LoginIdCheckResponse(!memberRepository.existsByLoginId(loginId));
	}

	/**
	 * 로그인
	 * 아이디 없음 / 비밀번호 틀림 → 둘 다 401 LOGIN_FAILED (어느 쪽인지 알려주지 않음)
	 */
	@Transactional(readOnly = true) // 조회만 함
	public LoginResponse login(LoginRequest request) {
		Member member = memberRepository.findByLoginId(request.loginId())
				.orElseThrow(() -> new BusinessException(ErrorCode.LOGIN_FAILED));

		// 입력한 비밀번호와 DB에 저장된 암호화된 비밀번호를 비교
		if (!passwordEncoder.matches(request.password(), member.getPassword())) {
			throw new BusinessException(ErrorCode.LOGIN_FAILED);
		}

		return new LoginResponse(member.getMemberId(), member.getName());
	}
}
