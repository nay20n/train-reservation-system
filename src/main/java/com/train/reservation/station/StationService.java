package com.train.reservation.station;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.train.reservation.station.dto.StationResponse;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class StationService {

	private final StationRepository stationRepository;

	/**
	 * 역 목록 (역 ID 순)
	 */
	@Transactional(readOnly = true)
	public List<StationResponse> getStations() {
		return stationRepository.findAllByOrderByStationIdAsc().stream()
				.map(StationResponse::from)
				.toList();
	}
}
