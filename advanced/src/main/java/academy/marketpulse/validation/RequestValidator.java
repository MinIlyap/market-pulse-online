package academy.marketpulse.validation;

import com.google.inject.Inject;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;

import java.util.Optional;
import java.util.stream.Collectors;

@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class RequestValidator {
    private final Validator validator;

    public <T> Optional<String> findError(T input) {
        if (input == null) {
            return Optional.of("Передайте данные запроса в JSON-объекте");
        }
        var violations = validator.validate(input);
        if (violations.isEmpty()) {
            return Optional.empty();
        }
        String message = violations.stream().map(ConstraintViolation::getMessage)
                .sorted().collect(Collectors.joining(". "));
        return Optional.of(message);
    }
}
