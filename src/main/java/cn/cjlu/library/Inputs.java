package cn.cjlu.library;

/** Shared validation for values entered in the menu or read from a snapshot. */
final class Inputs {
    private Inputs() { }

    static String required(String value, String field, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + "不能为空 / is required.");
        }
        String result = value.strip();
        if (result.length() > maxLength || result.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException(field + "过长或含控制字符 / is too long or contains control characters.");
        }
        return result;
    }

    static String id(String value) {
        String result = required(value, "ID", 64);
        if (!result.matches("[A-Za-z0-9][A-Za-z0-9_-]*")) {
            throw new IllegalArgumentException("ID 格式错误 / Invalid ID format.");
        }
        return result;
    }
}
