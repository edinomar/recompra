package br.com.redenova.recompra.whatsapp;

final class Phones {
    private Phones() {}

    /** Mantém só dígitos e acrescenta o DDI 55 (Brasil) quando o número vem sem ele. */
    static String normalize(String phone) {
        String d = phone.replaceAll("\\D", "");
        return d.length() <= 11 ? "55" + d : d;
    }

    static String firstName(String name) {
        return name.trim().split("\\s+")[0];
    }
}
