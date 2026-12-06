package cersei.giftservice.dto;

import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;
import lombok.Data;
import jakarta.validation.constraints.*;
import cersei.giftservice.model.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class GiftEventStatusChangeDto {
    @NotNull
    private GiftEventStatus status;
}
