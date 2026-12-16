package airport.common.dto;

import java.util.List;

// Итог завершения посадки: кто не явился и какой багаж снят с рейса.
public record CloseBoardingResult(List<NoShowItem> noShow, List<OffloadItem> offload) {
    public record NoShowItem(String name, String seat) {
    }

    public record OffloadItem(String tag, double weightKg) {
    }
}
