package cz.antik.newsletter.configuration;

public class Constants {

    public static String header = "<div><h1>Novinky na prodejně</h1></div>";

    public static String styleProduct = """
            <div style="padding: 20px; float: left; margin: 20px; background-color: #ebebeb; color: grey; text-align: center;">
            """;

    public static String footer = """
            </div></div></div><div style="background-color: #ebebeb;display:flex">
            <footer style="background-color: #ebebeb; color: #777;">
                <div style="float: left; margin: 20px; padding: 20px; width: 150px;">
                    <p><strong>Nová prodejna</strong></p>
                    <p>
                        <span>Spomyšl č.p. 147</span>,
                        <span>277 05</span><br>
                        Tel: <a href="tel:00420736275595">+420 736 275 595</a><br>
                        E-mail: <a href="mailto:nabytekspomysl@gmail.com" itemprop="email">nabytekspomysl@gmail.com</a><br>
                    </p>
                </div>
                <!-- Repeat similar blocks for other sections -->
            </footer></div>
            """;

    public static String tutorial = """
            <p>Zboží si lze u nás na stránkách rezervovat a osobně prohlédnout na naší prodejně nebo prodejním skladu a poté hned odvézt, případně vám, po předchozí dohodě, dopravu zajistíme my.
            
            Rezervace platí po dobu 3 dnů, pak bude rezervace zrušena.
            
            Dopravu na zboží přepravními společnostmi nezajišťujeme, ale je možné se na dopravě dohodnout přímo s námi.
            
            Platba je možná pouze hotově na místě.
            
            Lze platit i převodem na účet, ale pouze v momentě, kdy si zákazník produkt osobně prohlédne na prodejně či skladu.</p>
            """;

    public static String startButtons = "<div style=\"display: flex; font-family: Inter, sans-serif; text-decoration: none;\">";

    public static String buttonStyling = """
            <div style="width: 25%; margin: 30px; border: 1px darkolivegreen; color: black; background: #a6b1ac; cursor: pointer; padding: 20px; text-align: center;">
                <a href="
            """;

    public static String middleButton  = "\" target=\"_blank\"><h3>";

    public static String endOfButton = "</h3></a>\n</div>";

}
