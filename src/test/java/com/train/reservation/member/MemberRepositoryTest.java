package com.train.reservation.member;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;

/**
 * MemberRepository 테스트 (로컬 MySQL 사용)
 *
 * - @DataJdbcTest : Repository 관련 부분만 띄워서 테스트. 테스트마다 끝나면 자동 롤백 → 데이터가 남지 않음
 *                   (단, AUTO_INCREMENT 번호는 롤백되지 않아 건너뛸 수 있음)
 * - @AutoConfigureTestDatabase(NONE) : 스프링이 DB를 임시 DB로 바꾸지 않고 application.properties 의 MySQL을 그대로 사용
 *
 * 테스트 아이디는 실제 데이터와 겹치지 않도록 test_ 로 시작한다.
 */
@DataJdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class MemberRepositoryTest {

	@Autowired
	MemberRepository memberRepository;

	@Test
	@DisplayName("회원을 저장하면 memberId가 생기고, 다시 조회할 수 있다")
	void save() {
		// given
		Member member = Member.create("test_train01", "encoded-password", "홍길동", "010-1234-5678");

		// when
		Member saved = memberRepository.save(member); // INSERT

		// then
		assertThat(saved.getMemberId()).isNotNull();

		Member found = memberRepository.findById(saved.getMemberId()).orElseThrow(); // SELECT
		assertThat(found.getLoginId()).isEqualTo("test_train01");
		assertThat(found.getPassword()).isEqualTo("encoded-password");
		assertThat(found.getName()).isEqualTo("홍길동");
		assertThat(found.getPhone()).isEqualTo("010-1234-5678");
		assertThat(found.getMemberStatus()).isEqualTo(Member.STATUS_ACTIVE);
	}

	@Test
	@DisplayName("전화번호 없이도 저장할 수 있다")
	void saveWithoutPhone() {
		Member saved = memberRepository.save(Member.create("test_train02", "encoded-password", "김철수", null));

		Member found = memberRepository.findById(saved.getMemberId()).orElseThrow();
		assertThat(found.getPhone()).isNull();
	}

	@Test
	@DisplayName("existsByLoginId: 가입된 아이디면 true, 없는 아이디면 false")
	void existsByLoginId() {
		// given
		memberRepository.save(Member.create("test_train01", "encoded-password", "홍길동", null));

		// when & then
		assertThat(memberRepository.existsByLoginId("test_train01")).isTrue();
		assertThat(memberRepository.existsByLoginId("test_nobody")).isFalse();
	}

	@Test
	@DisplayName("findByLoginId: 가입된 아이디면 회원이 조회되고, 없는 아이디면 비어 있다")
	void findByLoginId() {
		// given
		Member saved = memberRepository.save(Member.create("test_train01", "encoded-password", "홍길동", null));

		// when & then
		assertThat(memberRepository.findByLoginId("test_train01"))
				.get()
				.extracting(Member::getMemberId)
				.isEqualTo(saved.getMemberId());

		assertThat(memberRepository.findByLoginId("test_nobody")).isEmpty();
	}
}
