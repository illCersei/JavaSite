package cersei.giftservice.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import java.util.Set;
import java.util.UUID;

@Data
public class EventRecipientsAddDto {
    @NotEmpty
    @Size(max = 200)
    private Set<@NotNull UUID> recipientIds;
}
