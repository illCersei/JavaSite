package cersei.giftservice.dto;

import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;
import lombok.Data;
import jakarta.validation.constraints.*;
import cersei.giftservice.model.*;
import java.util.UUID;
import java.time.OffsetDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class GroupMemberDto {
    private UUID groupId;

    private UUID userId;

    private GroupRole role;

    private OffsetDateTime joinedAt;
}
