package cersei.giftservice.dto;

import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;
import lombok.Data;
import jakarta.validation.constraints.*;
import cersei.giftservice.model.*;
import java.util.UUID;
import java.util.List;
import java.util.Set;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class GiftEventCreateDto {
    @NotBlank @Size(max = 150)
    private String title;

    @Size(max = 2000)
    private String description;

    @NotNull
    private LocalDate eventDate;

    @NotEmpty @Size(max = 200)
    private Set<@NotNull UUID> recipientIds;
}
