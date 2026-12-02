package ua.fitness.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** The annotated date of birth must correspond to at least the given age. */
@Documented
@Constraint(validatedBy = MinAgeValidator.class)
@Target({ElementType.FIELD, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface MinAge {
    int value();
    String message() default "Вік має бути не менше {value} років";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}