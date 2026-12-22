package ticketing.reservation.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ticketing.reservation.domain.Reservation;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {
}
