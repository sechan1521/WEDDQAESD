package me.user.chosungroulette;

public class HangulUtils {
    private static final char[] CHOSUNG = {
        'ㄱ', 'ㄲ', 'ㄴ', 'ㄷ', 'ㄸ', 'ㄹ', 'ㅁ', 'ㅂ', 'ㅃ',
        'ㅅ', 'ㅆ', 'ㅇ', 'ㅈ', 'ㅉ', 'ㅊ', 'ㅋ', 'ㅌ', 'ㅍ', 'ㅎ'
    };

    public static char getInitial(String text) {
        if (text == null || text.isEmpty()) return ' ';
        char ch = text.charAt(0);
        if (ch >= 0xAC00 && ch <= 0xD7A3) {
            int uniVal = ch - 0xAC00;
            return CHOSUNG[uniVal / (21 * 28)];
        }
        return ch;
    }

    public static char normalizeJamo(char c) {
        return switch (c) {
            case 'ㄲ' -> 'ㄱ';
            case 'ㄸ' -> 'ㄷ';
            case 'ㅃ' -> 'ㅂ';
            case 'ㅆ' -> 'ㅅ';
            case 'ㅉ' -> 'ㅈ';
            default -> c;
        };
    }
}
