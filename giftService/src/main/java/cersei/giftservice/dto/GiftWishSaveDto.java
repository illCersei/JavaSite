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
public class GiftWishSaveDto {
    @NotBlank @Size(max = 150)
    private String title;

    @Pattern(regexp = "^https://[^\\s]+$") @org.hibernate.validator.constraints.URL(protocol = "https") @Size(max = 2000)
    private String url;

    @DecimalMin("0.00") @Digits(integer = 10, fraction = 2)
    private BigDecimal price;

    @Pattern(regexp = "[A-Z]{3}")
    private String currency;

    @Size(max = 2000)
    private String comment;
}
