package com.train.reservation.member;

import org.springframework.data.repository.ListCrudRepository;

/**
 * member 테이블 접근.
 * save(), findById(), findAll(), deleteById() 등은 ListCrudRepository에 이미 있다.
 * 아래 메서드는 이름 규칙만 맞추면 Spring Data JDBC가 SQL을 만들어준다.
 */
public interface MemberRepository extends ListCrudRepository<Member, Integer> {

	/** SELECT COUNT(*) > 0 FROM member WHERE login_id = ? */
	boolean existsByLoginId(String loginId);
}
