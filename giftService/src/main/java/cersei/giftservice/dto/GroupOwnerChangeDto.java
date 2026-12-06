package cersei.giftservice.dto;

import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;
import lombok.Data;
import jakarta.validation.constraints.*;
import cersei.giftservice.model.*;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class GroupOwnerChangeDto {
    @NotNull
    private UUID userId;
}
