package com.lisovskyi.web.error.autoconfigure;

public record FieldErrorDto(
    String field, 
    Object rejectedValue, 
    String message,
    /** Name of the violated constraint, e.g. {@code NotBlank}, for client-side translation. */
    String code
) {
    public FieldErrorDto(String field, Object rejectedValue, String message) {
        this(field, rejectedValue, message, null);
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private String field;
        private Object rejectedValue;
        private String message;
        private String code;

        public Builder field(String field) {
            this.field = field;
            return this;
        }

        public Builder rejectedValue(Object rejectedValue) {
            this.rejectedValue = rejectedValue;
            return this;
        }

        public Builder message(String message) {
            this.message = message;
            return this;
        }

        public Builder code(String code) {
            this.code = code;
            return this;
        }

        public FieldErrorDto build() {
            return new FieldErrorDto(
                    field,
                    rejectedValue,
                    message,
                    code
            );
        }
    }
}
