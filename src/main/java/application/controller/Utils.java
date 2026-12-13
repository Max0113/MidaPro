package application.controller;

public class Utils {

    private Utils() {} // utility class, no instances

    public static String getItemImage(String name) {
        if (name == null) return null;

        String slug = name.toLowerCase()
                          .replace('é', 'e')
                          .replace('è', 'e')
                          .replace('ê', 'e')
                          .replace('à', 'a')
                          .replace('â', 'a')
                          .replace('ô', 'o')
                          .replace('î', 'i')
                          .replace('ï', 'i')
                          .replace('û', 'u')
                          .replace('ü', 'u')
                          .replace('ç', 'c')
                          .replace('æ', 'a')
                          .replace("œ", "oe")
                          .replace("'", "")
                          .trim()
                          .replaceAll("[^a-z0-9]+", "_");  // spaces & symbols -> "-"

        return "/application/assets/images/" + slug + ".jpg";
    }
}