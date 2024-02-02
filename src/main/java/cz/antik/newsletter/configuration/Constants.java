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

    public static String middleButton = "\" target=\"_blank\"><h3>";

    public static String endOfButton = "</h3></a>\n</div>";


    public static String simpleProduct = """
        <div style="width: 150px;
         margin: 10px;
         background-color: #ebebeb; color: #333; 
         text-align: center; 
         padding: 20px; 
         float:left">
                    <a href="%s%s" target="_blank" style="text-decoration: none; color: #333;">
                        <img src="%s" alt="alternatetext" width="150" height="150" style="border-radius: 8px;">
                        <h3 style="max-width: 150px; height: 40px; margin-top: 10px;">%s</h3>
                    </a>
                </div>
        """;

    public static String simpleProduct2 = """
        <div style="padding:20px 20px 20px 20px;float:left;
        margin:20px 20px 20px 20px;
        background-color:#ebebeb;
        color:grey;text-align:center">
        <a href="%s%s" target="_blank" style="text-decoration: none; color: #333;">
            <img src="%s" alt="alternatetext" width="150" height="150" style="border-radius: 8px;">
            <h3 style="max-width:150px;height:40px">%s</h3>
        </a>
        </div>
        """;

    public static String email = """
        <div id=":nt" style="font-family: Inter, sans-serif ;
         text-decoration: none ;
          margin: 0 auto ;
          ">
            <div style="background-color: #f2f2f2 ;
             text-align: center ;
              padding: 20px ;
              ">
                <h1 style="color: #333 ;
                ">Novinky na prodejně</h1>
            </div>
            <div style="display: flex ;
             font-family: Inter, sans-serif ;
              text-decoration: none ;
              ">
                <div style="width: 48% ;
                 margin: 10px ;
                  border: 1px solid darkolivegreen ;
                   color: white ;
                    background: #4CAF50 ;
                     padding: 20px ;
                      text-align: center ;
                      ">
                    <a href="http://antik-spomysl-newsletter.s3-website.eu-north-1.amazonaws.com/categories/pkupka27@gmail.com" target="_blank" style="text-decoration: none ;
                     color: white ;
                     ">
                        <h3>Odebírat pouze určité kategorie</h3>
                    </a>
                </div>
                <div style="width: 48% ;
                 margin: 10px ;
                  border: 1px solid darkolivegreen ;
                   color: white ;
                    background: #4CAF50 ;
                     padding: 20px ;
                      text-align: center ;
                      ">
                    <a href="http://antik-spomysl-newsletter.s3-website.eu-north-1.amazonaws.com/subscription/pkupka27@gmail.com" target="_blank" style="text-decoration: none ;
                     color: white ;
                     ">
                        <h3>Zrušit odběr</h3>
                    </a>
                </div>
            </div>
            <div style="display:flex">
                    <div>
                        <div style="padding:20px 20px 20px 20px">
               """;
    public static String email2 = """
            </div>
                    </div>
                </div>
            <div style="background-color: #ebebeb ;
            display:flex">
                <footer style="background-color: #ebebeb ;
            color: #777 ;
           ">
                    <div style="float:left ;
                    margin: 20px 20px 20px 20px ;
                    padding: 20px 20px 20px 20px ;
                     width:150px">
                        <p><strong>Nová prodejna</strong></p>
                        <p>
                            <span>Spomyšl č.p. 147</span>,
                            <span>277 05</span>
                            </span><br>
                            Tel: <a href="tel:00420736275595" class="visible-xs-inline-block">+420 736 275 595</a><br>
                            E-mail: <a href="mailto:nabytekspomysl@gmail.com" itemprop="email">nabytekspomysl@gmail.com</a><br>
                        </p>
                    </div>
                    <div style="float:left ;
                    margin: 20px 20px 20px 20px ;
                    padding: 20px 20px 20px 20px ;
                     width:150px">
                        <p><strong>Stará prodejna</strong></p>
                        <p>
                            <span>Spomyšl č.p. 147</span>,
                            <span>277 05</span>
                            </span><br>
                            Tel:<a href="tel:00420315691252" class="visible-xs-inline-block">+420 315 691 252</a><br>
                            E-mail: <a href="mailto:obchod@antik-spomysl.cz" itemprop="email">obchod@antik-spomysl.cz</a><br>
                        </p>
                    </div>
                    <div style="float:left ;
                    margin: 20px 20px 20px 20px ;
                    padding: 20px 20px 20px 20px ;
                     width:150px">
                        <p><strong>Antik díly</strong></p>
                        <p>
                            <span>Spomyšl č.p. 147</span>,
                            <span>277 05</span>
                            </span><br>
                            Tel: <a href="tel:00420315691252" class="visible-xs-inline-block">+420 315 691 252 </a><br>
                            E-mail: <a href="mailto:info@antik-dily.cz" itemprop="email">info@antik-dily.cz</a><br>
                        </p>
                    </div>
                    <div style="float:left;
                    margin: 20px 20px 20px 20px;
                    padding: 20px 20px 20px 20px;
                     width:150px">
                        <p><strong>Půjčovna</strong></p>
                        <p>
            <span itemprop="address" itemscope="" itemtype="http://schema.org/PostalAddress">
                            <span itemprop="streetAddress">Spomyšl č.p. 146</span>,
                                    <span itemprop="postalCode">277 05</span>
                            </span><br>
                            Tel: <a href="tel:00420315691252" class="visible-xs-inline-block">+420 315 691 252 </a><br>
                            E-mail: <a href="mailto:pujcovna@antik-spomysl.cz" itemprop="email">pujcovna@antik-spomysl.cz</a><br>
                        </p>
                    </div>
                </footer>
            </div>
        </div>  
        """;

    public static String noNewProducts = """
        "<p>Tento týden ve vámi vybraných kategoriích nejsou žádné nové produkty</p>
        <p>Navštivte naši stránku <a href="http://www.antik-spomysl.cz">antik-spomysl.cz</a> pro zobrazení nových produktů v jiných kategoriích</p>";
        """;

}
