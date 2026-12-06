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
@Table(name = "event_recipient")
@Getter
@Setter
@NoArgsConstructor
public class EventRecipient {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "event_id", nullable = false)
    private UUID eventId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;
}
