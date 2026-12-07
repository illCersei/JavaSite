package cersei.giftservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class GiftEventUpdateDto {
    @NotBlank @Size(max = 150)
    private String title;

    @Size(max = 2000)
    private String description;

    @NotNull
    private LocalDate eventDate;
}
