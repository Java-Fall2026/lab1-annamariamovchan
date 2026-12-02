package ua.fitness.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import ua.fitness.model.MembershipPass;

public class EndAfterStartValidator implements ConstraintValidator<EndAfterStart, MembershipPass> {
    @Override
    public boolean isValid(MembershipPass pass, ConstraintValidatorContext context) {
        if (pass == null || pass.startDate() == null || pass.endDate() == null) {
            return true; // missing dates are reported by @NotNull
        }
        boolean valid = pass.endDate().isAfter(pass.startDate());
        if (!valid) {
            // attach the violation to endDate so the report names the field
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                    .addPropertyNode("endDate")
                    .addConstraintViolation();
        }
        return valid;
    }
}