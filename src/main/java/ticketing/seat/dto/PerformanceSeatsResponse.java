package ticketing.seat.dto;

import lombok.Getter;
import ticketing.concert.domain.Performance;
import ticketing.seat.domain.Seat;
import ticketing.seat.domain.SeatStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 회차 좌석 조회 응답.
 * 엔티티를 그대로 반환하지 않는 이유: LAZY 연관관계 직렬화 오류, 내부 필드 노출,
 * 엔티티 변경이 API 스펙 변경으로 번지는 문제를 막기 위함.
 */
@Getter
public class PerformanceSeatsResponse {

    private final Long performanceId;
    private final String concertTitle;
    private final String venue;
    private final LocalDateTime startAt;
    private final int totalSeats;
    private final long availableSeats;
    private final List<SeatResponse> seats;

    private PerformanceSeatsResponse(Performance performance, List<Seat> seats) {
        this.performanceId = performance.getId();
        this.concertTitle = performance.getConcert().getTitle();
        this.venue = performance.getConcert().getVenue();
        this.startAt = performance.getStartAt();
        this.totalSeats = seats.size();
        this.availableSeats = seats.stream().filter(s -> s.getStatus() == SeatStatus.AVAILABLE).count();
        this.seats = seats.stream().map(SeatResponse::new).collect(Collectors.toList());
    }

    public static PerformanceSeatsResponse of(Performance performance, List<Seat> seats) {
        return new PerformanceSeatsResponse(performance, seats);
    }

    @Getter
    public static class SeatResponse {
        private final Long seatId;
        private final String seatNo;
        private final String grade;
        private final int price;
        private final String status;

        private SeatResponse(Seat seat) {
            this.seatId = seat.getId();
            this.seatNo = seat.getSeatNo();
            this.grade = seat.getGrade().name();
            this.price = seat.getPrice();
            this.status = seat.getStatus().name();
        }
    }
}
