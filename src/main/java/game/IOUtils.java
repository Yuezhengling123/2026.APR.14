package game;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * A utility class that provides methods to read property files.
 */
public class IOUtils {
    /***
     * Read a properties file and return a Properties object
     * @param configFile: the path to the properties file
     * @return Properties object
     */
    public static Properties readPropertiesFile(String configFile) {
        Properties appProps = new Properties();
        try (var reader = Files.newBufferedReader(Path.of(configFile), StandardCharsets.UTF_8)) {
            appProps.load(reader);
        } catch(IOException ex) {
            System.err.println("Error with " + configFile);
            System.exit(-1);
        }

        return appProps;
    }
}
