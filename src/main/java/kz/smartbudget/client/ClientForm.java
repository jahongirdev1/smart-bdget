package kz.smartbudget.client;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** What the client form submits; a blank optional field is stored as null. */
public record ClientForm(
        @NotBlank @Size(max = 200) String name,
        @Pattern(regexp = "^$|^\\+?[0-9 ()-]{7,20}$") String phone,
        @Pattern(regexp = "^$|^\\d{12}$") String iinBin,
        @Size(max = 500) String note) {

    public static ClientForm empty() {
        return new ClientForm("", "", "", "");
    }

    public static ClientForm of(Client client) {
        return new ClientForm(client.name(), orEmpty(client.phone()), orEmpty(client.iinBin()), orEmpty(client.note()));
    }

    String nameOrNull() {
        return blankToNull(name);
    }

    String phoneOrNull() {
        return blankToNull(phone);
    }

    String iinBinOrNull() {
        return blankToNull(iinBin);
    }

    String noteOrNull() {
        return blankToNull(note);
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }

    private static String orEmpty(String text) {
        return text == null ? "" : text;
    }
}
