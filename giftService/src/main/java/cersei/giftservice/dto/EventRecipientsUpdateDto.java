package cersei.giftservice.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.Set;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class EventRecipientsUpdateDto {
    @NotNull @Size(max = 200)
    private Set<@NotNull UUID> recipientIds;
}
