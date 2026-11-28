package com.train.reservation.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.relational.core.conversion.DbActionExecutionException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.train.reservation.global.exception.BusinessException;
import com.train.reservation.global.exception.ErrorCode;
import com.train.reservation.member.dto.SignupRequest;
import com.train.reservation.member.dto.SignupResponse;

/**
 * MemberService 테스트 (DB 사용 안 함)
 *
 * - @Mock        : 가짜 객체. 실제 DB에 가지 않고, given(...) 으로 정해준 값만 돌려준다.
 * - @InjectMocks : 위 가짜 객체들을 넣어서 진짜 MemberService 를 만든다.
 * → Service 의 "로직"만 확인하는 테스트
 */
@ExtendWith(MockitoExtension.class)
class MemberServiceTest {

	@Mock
	MemberRepository memberRepository;

	@Mock
	PasswordEncoder passwordEncoder;

	@InjectMocks
	MemberService memberService;

	SignupRequest request = new SignupRequest("test_train01", "1234", "홍길동", "010-1234-5678");

	@Test
	@DisplayName("회원가입 성공: 비밀번호를 암호화해서 저장하고 memberId를 돌려준다")
	void signupSuccess() {
		// given
		given(memberRepository.existsByLoginId("test_train01")).willReturn(false);
		given(passwordEncoder.encode("1234")).willReturn("encoded-1234");
		given(memberRepository.save(any(Member.class))).willAnswer(invocation -> {
			Member member = invocation.getArgument(0);
			ReflectionTestUtils.setField(member, "memberId", 1); // DB가 번호를 붙여준 것처럼
			return member;
		});

		// when
		SignupResponse response = memberService.signup(request);

		// then
		assertThat(response.memberId()).isEqualTo(1);

		// save() 에 넘어간 회원 정보 확인
		ArgumentCaptor<Member> captor = ArgumentCaptor.forClass(Member.class);
		verify(memberRepository).save(captor.capture());
		Member saved = captor.getValue();
		assertThat(saved.getLoginId()).isEqualTo("test_train01");
		assertThat(saved.getPassword()).isEqualTo("encoded-1234"); // 원래 비밀번호 "1234"가 아님
		assertThat(saved.getName()).isEqualTo("홍길동");
		assertThat(saved.getPhone()).isEqualTo("010-1234-5678");
		assertThat(saved.getMemberStatus()).isEqualTo(Member.STATUS_ACTIVE);
	}

	@Test
	@DisplayName("중복 아이디: DUPLICATE_LOGIN_ID 에러가 나고 저장하지 않는다")
	void signupDuplicateLoginId() {
		// given
		given(memberRepository.existsByLoginId("test_train01")).willReturn(true);

		// when & then
		assertThatThrownBy(() -> memberService.signup(request))
				.isInstanceOf(BusinessException.class)
				.extracting("errorCode")
				.isEqualTo(ErrorCode.DUPLICATE_LOGIN_ID);

		verify(memberRepository, never()).save(any());
	}

	@Test
	@DisplayName("동시 가입: 중복 확인은 통과했지만 DB 유니크 제약에 걸리면 DUPLICATE_LOGIN_ID 에러가 난다")
	void signupDuplicateKeyFromDb() {
		// given
		given(memberRepository.existsByLoginId("test_train01")).willReturn(false);
		given(passwordEncoder.encode("1234")).willReturn("encoded-1234");
		given(memberRepository.save(any(Member.class)))
				.willThrow(new DbActionExecutionException(null, new DuplicateKeyException("uq_member_login_id")));

		// when & then
		assertThatThrownBy(() -> memberService.signup(request))
				.isInstanceOf(BusinessException.class)
				.extracting("errorCode")
				.isEqualTo(ErrorCode.DUPLICATE_LOGIN_ID);
	}
}
