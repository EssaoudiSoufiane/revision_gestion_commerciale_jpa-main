package org.example.web;

import com.sun.net.httpserver.HttpServer;
import org.example.DonneesDemo;
import org.example.service.RapportVentesService;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.YearMonth;

/**
 * Exposition du rapport de ventes "via un servlet simple".
 * Le projet tourne en Java SE (sans WildFly) : on utilise le serveur HTTP integre au JDK,
 * le handler joue exactement le role de la methode doGet() d'un HttpServlet.
 *
 *   http://localhost:8090/rapport            -> mois precedent
 *   http://localhost:8090/rapport?mois=2026-11
 */
public class RapportVentesServer {

    public static void main(String[] args) throws Exception {
        System.setProperty("net.bytebuddy.experimental", "true");
        DonneesDemo.charger();
        RapportVentesService service = new RapportVentesService();

        HttpServer server = HttpServer.create(new InetSocketAddress(8090), 0);
        server.createContext("/rapport", exchange -> {
            String query = exchange.getRequestURI().getQuery();
            YearMonth mois = (query != null && query.startsWith("mois="))
                    ? YearMonth.parse(query.substring(5))
                    : YearMonth.now().minusMonths(1);

            StringBuilder json = new StringBuilder("{\n  \"mois\": \"" + mois + "\",\n  \"lignes\": [\n");
            var lignes = service.chiffreAffairesParCategorie(mois);
            for (int i = 0; i < lignes.size(); i++) {
                var l = lignes.get(i);
                json.append("    {\"categorie\": \"").append(l.getCategorie())
                        .append("\", \"chiffreAffaires\": ").append(l.getChiffreAffaires()).append("}")
                        .append(i < lignes.size() - 1 ? ",\n" : "\n");
            }
            json.append("  ]\n}\n");

            byte[] body = json.toString().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(body);
            }
        });
        server.start();
        System.out.println("Rapport de ventes : http://localhost:8090/rapport");
    }
}
