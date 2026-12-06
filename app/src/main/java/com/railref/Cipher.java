package com.railref;

/** Посимвольная замена из метода k.a(String) исходной программы railway_gps. */
final class Cipher {
    private static final String FROM = "!&+^#<>@%-]YW$dr";
    private static final String TO = "0123456789.НЧывВ";

    private Cipher() {}

    static String decode(String line) {
        char[] c = line.toCharArray();
        for (int i = 0; i < c.length; i++) {
            int k = FROM.indexOf(c[i]);
            if (k >= 0) c[i] = TO.charAt(k);
        }
        return new String(c);
    }
}
