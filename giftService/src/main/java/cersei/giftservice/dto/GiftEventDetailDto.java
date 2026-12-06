package cersei.giftservice.dto;

import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;
import lombok.Data;
import jakarta.validation.constraints.*;
import cersei.giftservice.model.*;
import java.util.UUID;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class GiftEventDetailDto {
    private GiftEventDto event;

    private List<UUID> recipientIds;

    private List<GiftWishDto> wishes;
}
