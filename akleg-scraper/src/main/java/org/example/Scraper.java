package org.example;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.FileWriter;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Scraper {
    public static void main(String[] args) {

        System.out.println("🚀 Starting Alaska Senate Scraper...");

        WebDriver driver = new ChromeDriver();
        WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(10));

        driver.get("https://akleg.gov/senate.php");

        // ======= 1. Collect all senator info and profile URLs first =======
        WebElement people = wait.until(ExpectedConditions.presenceOfElementLocated(
                By.cssSelector("#tab1-2 ul:nth-child(1) > li:nth-child(1) > ul:nth-child(1)")
        ));

        List<Map<String, String>> senatorLinks = new ArrayList<>();

        for (WebElement person : people.findElements(By.tagName("li"))) {
            try {
                String name = person.findElement(By.cssSelector("strong.name")).getText();
                String profileUrl = person.findElement(By.cssSelector("a[href*='Member/Detail']")).getAttribute("href");

                List<WebElement> details = person.findElements(By.cssSelector("dl dd"));
                String address = details.size() > 0 ? details.get(0).getText() : "N/A";
                String party = details.size() > 1 ? details.get(1).getText() : "N/A";
                String position = details.size() > 2 ? "District " + details.get(2).getText() : "N/A";
                String phone = details.size() > 3 ? details.get(3).getText() : "N/A";

                String imgUrl = person.findElement(By.tagName("img")).getAttribute("src");
                if (imgUrl.startsWith("//")) imgUrl = "https:" + imgUrl;

                Map<String, String> senator = new HashMap<>();
                senator.put("name", name);
                senator.put("profileUrl", profileUrl);
                senator.put("address", address);
                senator.put("party", party);
                senator.put("position", position);
                senator.put("phone", phone);
                senator.put("imgUrl", imgUrl);

                senatorLinks.add(senator);

                System.out.println("✓ " + name + " (" + party + ")");
            } catch (Exception e) {
                System.out.println("⚠️ Error reading basic info: " + e.getMessage());
            }
        }

        // ======= 2. Navigate to each profile page and extract more info =======
        List<Map<String, String>> allSenators = new ArrayList<>();
        int count = 0;

        for (Map<String, String> s : senatorLinks) {
            count++;
            try {
                driver.navigate().to(s.get("profileUrl"));
                wait.until(ExpectedConditions.presenceOfElementLocated(By.tagName("body")));

                // Extract email
                String email = "N/A";
                try {
                    WebElement emailElement = driver.findElement(By.xpath("//strong[text()='Email:']/following-sibling::a"));
                    email = emailElement.getText().trim();
                } catch (Exception ignored) {}

                // Extract session address
                String sessionAddress = "N/A";
                try {
                    WebElement sessionDiv = driver.findElement(By.xpath("//strong[text()='Session Contact']/parent::div"));
                    sessionAddress = sessionDiv.getText().replace("Session Contact", "").trim();
                } catch (Exception ignored) {}

                // Build JSON map
                Map<String, String> senatorJSON = new LinkedHashMap<>();
                senatorJSON.put("name", s.get("name"));
                senatorJSON.put("title", "Senator");
                senatorJSON.put("party", s.get("party"));
                senatorJSON.put("type", s.get("position"));
                senatorJSON.put("country", "USA");
                senatorJSON.put("url", s.get("profileUrl"));

                String otherinfo = "Email: " + email +
                                   ", Phone: " + s.get("phone") +
                                   ", Address: " + (sessionAddress.equals("N/A") ? s.get("address") : sessionAddress) +
                                   ", Image: " + s.get("imgUrl");
                senatorJSON.put("otherinfo", otherinfo);

                allSenators.add(senatorJSON);

            } catch (Exception e) {
                System.out.println("❌ Error processing senator: " + s.get("name") + " -> " + e.getMessage());
            }
        }

        // ======= 3. Save to JSON file =======
        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        try (FileWriter writer = new FileWriter("output/alaska_senators_transformed.json")) {
            gson.toJson(allSenators, writer);
            System.out.println("\n✅ Data saved to output/alaska_senators_transformed.json");
        } catch (Exception e) {
            e.printStackTrace();
        }

        System.out.println("\nTotal Senators Processed: " + count);
        driver.quit();
        System.out.println("Scraping complete!");
    }
}
