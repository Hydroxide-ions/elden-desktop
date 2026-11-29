package com.elden.desktop;

final class Contact {
    final String name;
    final String number;

    Contact(String name, String number) {
        this.name = name == null ? "" : name;
        this.number = number == null ? "" : number;
    }

    String digits() {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < number.length(); i++) {
            char ch = number.charAt(i);
            if (Character.isDigit(ch)) b.append(ch);
        }
        return b.toString();
    }

    String label() {
        return name.isEmpty() ? number : name;
    }
}
