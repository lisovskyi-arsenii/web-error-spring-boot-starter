package com.lisovskyi.web.error.autoconfigure;

public record FieldErrorDto(
    String field, 
    Object rejectedValue, 
    String message
) {
    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private String field;
        private Object rejectedValue;
        private String message;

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

        public FieldErrorDto build() {
            return new FieldErrorDto(
                    field,
                    rejectedValue,
                    message
            );
        }
    }
}
