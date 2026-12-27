package application.util;

public class Utils {

    private Utils() {} // utility class, no instances

    /**
     * Converts a dish name into the image file name used in resources.
     * Example: "Tajine Poulet Citron" -> "/application/assets/images/tajine_poulet_citron.jpg"
     */
    public static String getItemImage(String name) {
        if (name == null) return null;

        String slug = name.toLowerCase()
                          .replace('à', 'a')
                          .replace('â', 'a')
                          .replace('ä', 'a')
                          .replace('ç', 'c')
                          .replace('é', 'e')
                          .replace('è', 'e')
                          .replace('ê', 'e')
                          .replace('ë', 'e')
                          .replace('î', 'i')
                          .replace('ï', 'i')
                          .replace('ô', 'o')
                          .replace('ö', 'o')
                          .replace('ù', 'u')
                          .replace('û', 'u')
                          .replace('ü', 'u')
                          .replace("œ", "oe")
                          .replace("'", "")
                          .trim()
                          .replaceAll("[^a-z0-9]+", "_");

        return "/application/assets/images/" + slug + ".jpg";
    }
}
