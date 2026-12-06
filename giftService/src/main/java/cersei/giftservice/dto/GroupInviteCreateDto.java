package cersei.giftservice.dto;

import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;
import lombok.Data;
import jakarta.validation.constraints.*;
import cersei.giftservice.model.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class GroupInviteCreateDto {
    @Min(1) @Max(720)
    private int validHours;

    @Min(1) @Max(1000)
    private int maxUses;
}
