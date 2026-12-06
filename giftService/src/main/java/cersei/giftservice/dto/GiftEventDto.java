package cersei.giftservice.dto;

import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;
import lombok.Data;
import jakarta.validation.constraints.*;
import cersei.giftservice.model.*;
import java.util.UUID;
import java.time.LocalDate;
import java.time.OffsetDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class GiftEventDto {
    private UUID id;

    private UUID groupId;

    private String title;

    private String description;

    private LocalDate eventDate;

    private GiftEventStatus status;

    private OffsetDateTime createdAt;
}
