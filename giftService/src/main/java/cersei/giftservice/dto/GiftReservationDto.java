package cersei.giftservice.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.OffsetDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class GiftReservationDto {
    private GiftWishDto wish;
    private GiftEventDto event;
    private GiftGroupDto group;
    private OffsetDateTime reservedAt;
}
