package cersei.giftservice.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import java.util.UUID;
import java.util.List;
import java.util.Set;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.math.BigDecimal;

@Entity
@Table(name = "gift_reservation")
@Getter
@Setter
@NoArgsConstructor
public class GiftReservation {

    @Id
    @Column(name = "wish_id")
    private UUID wishId;

    @Column(name = "giver_id", nullable = false)
    private UUID giverId;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();
}
