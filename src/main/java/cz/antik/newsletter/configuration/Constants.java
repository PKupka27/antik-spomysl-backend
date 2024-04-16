package cz.antik.newsletter.configuration;

public class Constants {

    public static String simpleProduct = """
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

    public static String simpleProductWithPrice = """
        <div style="padding:20px 20px 20px 20px;float:left;
        margin:20px 20px 20px 20px;
        background-color:#ebebeb;
        color:grey;text-align:center">
        <a href="%s%s" target="_blank" style="text-decoration: none; color: #333;">
            <img src="%s" alt="alternatetext" width="150" height="150" style="border-radius: 8px;">
            <h3 style="max-width:150px;height:40px">%s</h3>
            <h3 style="max-width:150px;height:40px">%s Kč</h3>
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
                    <a href="http://www.antik-spomysl.cz/categories/" target="_blank" style="text-decoration: none ;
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
                    <a href="http://www.antik-spomysl.cz/subscription/" target="_blank" style="text-decoration: none ;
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

    public static String subscriptionConfirmationEmail = """
         <div style="width: 100%; max-width: 400px; margin: 30px auto; border: 1px solid darkolivegreen; color: black; background-color: #a6b1ac; padding: 20px; text-align: center;">
         <p>Prosíme potvrďte odběr kliknutím na tlačítko níže</p>
        <a href="https://www.antik-spomysl.cz/subscription-confirm/""";
    public static String subscriptionConfirmationEmail2 = """
         " target="_blank" style=\"display: inline-block; background-color: darkolivegreen; color: white; text-decoration: none; padding: 10px 20px; border-radius: 5px; transition: background-color 0.3s ease;\">Potvrdit odběr</a>
               </div>""";

    public static String emailWithoutButtons = """
        <div id=":nt"style="font-family: Inter, sans-serif ;
    text-decoration:none;
    margin:0auto;
          ">
            <div style="background-color: #f2f2f2 ;
    text-align:center;
    padding:20px;
              ">
                <h1 style="color: #333 ;
        ">Prodané produkty za minulý týden</h1>
            </div>
            <div style="display:flex">
                    <div>
                        <div style="padding:20px 20px 20px 20px">
        """;

    public static String reservationCreationConfirmationEmail = """
        <!
    DOCTYPE html>
        <html lang="cs">
        <head>
          <meta charset="UTF-8">
          <meta name="viewport"content="width=device-width, initial-scale=1.0">
    <title> Potvrzení rezervace</title>
        </head>
        <body>
                
        <p>
    <strong> Vážený pane/
    Vážená paní,</strong></p>

    <p> Děkujeme za
    Vaši rezervaci
    našich produktů!</p>

    <p> Váš požadavek
    na rezervaci
    byl úspěšně
    odeslán.Rezervace vyřizujeme
    každý všední
    den ráno.
    Potvrzovací email
    s podrobnostmi
    o Vaší
    rezervaci obdržíte
    v nejbližší
    pracovní den. </p>
                
        <p>Prosím,
    vyčkejte na
    potvrzovací email, než
    si vyzvednete
    Vaši
    rezervaci .</p>

    <p> Nejste si
    jistí,
    jak vyzvednout
    Vaši rezervaci, jak
    probíhá platba, nebo
    máte jiný
    dotaz ohledně
    Vašeho nákupu?
    Navštivte náš
    návod "Jak nakupovat",
    který naleznete
    na tomto
    odkazu<a href = "https://www.antik-spomysl.cz/tutorial" > zde </a>,
    kde najdete
    odpovědi na
    Vaše otázky.
    Pokud i
    přesto budete
    potřebovat další
    pomoc,
    neváhejte se
    nás obrátit.</p>

    <p> V případě
    jakýchkoliv dotazů
    nás neváhejte
    kontaktovat:</p>
        <ul>
          <li>
    <strong> STARÁ PRODEJNA</strong>-Spomyšl 147,277 05,tel.číslo +420 315 691 252,e-
    mail<a href = "mailto:obchod@antik-spomysl.cz" > obchod
    @antik-spomysl.cz</a></li>
          <li>
    <strong> NOVÁ
        PRODEJNA</strong>-Spomyšl 146,277 05,tel.číslo +420 736 275 595,e-mail: <a href="mailto:nabytekspomysl@gmail.com">nabytekspomysl@gmail.com</a></li>
        </ul>

    <p> Děkujeme za
    pochopení a
    těšíme se
    na Vaši
    návštěvu!</p>
                
        <!--<p><a href="#">
    ZRUŠIT REZERVACI</a></p>-->

    <p> S pozdravem, <br> Nábytek Spomyšl
    s.r.o .</p>
                
        <p><img src="https://antik-pictures.s3.eu-north-1.amazonaws.com/logo.png"alt="Logo"></p>

    <p> Toto je
    automatický e-mail,
    prosím neodpovídejte.</p>
                
        </body>
        </html>

        """;

    public static String subscriptionAfterConfirmationEmail = """
        <!DOCTYPE html>
        <html lang="cs">
        <head>
            <meta charset="UTF-8">
            <meta name="viewport" content="width=device-width, initial-scale=1.0">
            <title>Registrace k odběru novinek</title>
        </head>
        <body>
        <div style="font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto; padding: 20px;">
            <p><strong>Vážený pane/Vážená paní,</strong></p>
            <p>Srdečně Vám děkujeme za registraci k odběru novinek na našem webu <a href="http://www.antik-spomysl.cz">www.antik-spomysl.cz</a>.</p>
            <p>Těší nás, že se zajímáte o naše produkty a novinky. Od této chvíle Vám budeme každý pátek ráno zasílat informační e-mail s přehledem nejnovějších produktů zařazených do prodeje.</p>
            <p>V příštím emailu budete mít možnost si upravit odběr dle Vašich preferencí. Můžete si vybrat kategorie produktů, které Vás nejvíce zajímají, a budete tak dostávat pouze relevantní informace.</p>
            <p>Nejste si jistí, jak vyzvednout Vaši rezervaci, jak probíhá platba, nebo máte jiný dotaz ohledně Vašeho nákupu? Navštivte náš <a href="http://www.antik-spomysl.cz/tutorial">návod "Jak nakupovat"</a>, který naleznete na tomto odkazu, kde najdete odpovědi na Vaše otázky. Pokud i přesto budete potřebovat další pomoc, neváhejte a kontaktujte nás.</p>
            <p>Chcete vědět více?</p>
            <p>Sledujte nás na sociálních sítích:</p>
            <ul>
                <li>Instagram: <a href="https://www.instagram.com/antik_spomysl/">ZDE</a></li>
                <li>Facebook: <a href="https://www.facebook.com/Antik-Spomy%C5%A1l-278740845651/?fref=ts">ZDE</a></li>
            </ul>
            <p>S pozdravem,<br>Nábytek Spomyšl s.r.o.</p>
            <p><img src="https://antik-pictures.s3.eu-north-1.amazonaws.com/logo.png" alt="Logo"></p>
            <p><strong>STARÁ PRODEJNA</strong> - Spomyšl 147, 277 05<br>tel. číslo: +420 315 691 252, e-mail: <a href="mailto:obchod@antik-spomysl.cz">obchod@antik-spomysl.cz</a></p>
            <p><strong>NOVÁ PRODEJNA</strong> - Spomyšl 146, 277 05<br>tel. číslo: +420 736 275 595, e-mail: <a href="mailto:nabytekspomysl@gmail.com">nabytekspomysl@gmail.com</a></p>
            <p style="font-size: 80%; color: #999;">Toto je automatický e-mail, prosím neodpovídejte.</p>
        </div>
        </body>
        </html>
                
        """;

    public static String reservationConfirmationEmail1 = """
        <!DOCTYPE html>
        <html lang="cs">
        <head>
        <meta charset="UTF-8">
        <meta name="viewport" content="width=device-width, initial-scale=1.0">
        <title>Potvrzení rezervace</title>
        </head>
        <body>
                
        <p>Vážený pane/Vážená paní,</p>
        <p>Tímto e-mailem Vám potvrzujeme Vaši rezervaci:</p>
        <ul>
          <li>Produkty: 
        """;

    public static String reservationConfirmationEmail2 = "</li><li>Platnost Vaší rezervace: %s</li></ul>";

    public static String reservationConfirmationEmail3 = "<p>Bohužel produkty %s již nejsou dostupné a nemohli jsme je pro vás rezervovat</p>";

    public static String reservationConfirmationEmail4 = """
        <p>Vaši rezervaci si můžete vyzvednout na adrese Spomyšl 147, 277 05 v provozní době:</p>
        <ul>
          <li>Po-Pá: 9:00 - 16:45</li>
          <li>So: 13:00 - 16:45</li>
        </ul>
        <p>V neděli a o státních svátcích máme zavřeno. Při rozměrnějším zboží doporučujeme, abyste přijeli s někým, kdo nám pomůže s naložením.</p>
        <p>Mezi 12:00 a 13:00 prosím počítejte s možným čekáním při výdeji z důvodu oběda.</p>
        <p>V případě jakýchkoliv dotazů nás neváhejte kontaktovat.</p>
        """;

    public static String reservationConfirmationEmail5OldStore = """
        <p>Děkujeme za Vaši rezervaci a těšíme se na Vaši návštěvu!</p>
        <p>S pozdravem,</p>
        <p>Ilona Horáčková</p>
        <p>Nábytek Spomyšl s.r.o.</p>
                
        <p><strong>STARÁ PRODEJNA</strong> - Spomyšl 147, 277 05, tel. číslo +420 315 691 252, e-mail <a href="mailto:obchod@antik-spomysl.cz">obchod@antik-spomysl.cz</a></p>
                
        <img src="https://antik-pictures.s3.eu-north-1.amazonaws.com/logo.png" alt="Logo" width="100">
                
        </body>
        </html>
        """;

    public static String reservationConfirmationEmail5NewStore = """
        <p>V případě jakýchkoliv dotazů nás neváhejte kontaktovat.</p>
        <p>Děkujeme za Vaši rezervaci a těšíme se na Vaši návštěvu!</p>
        <p>S pozdravem,</p>
        <p>Jakub Klempíř</p>
        <p>Nábytek Spomyšl s.r.o.</p>
                
        <p><strong>NOVÁ PRODEJNA</strong> - Spomyšl 146, 277 05, tel. číslo +420 736 275 595, e-mail: <a href="mailto:nabytekspomysl@gmail.com">nabytekspomysl@gmail.com</a></p>
                
        <img src="https://antik-pictures.s3.eu-north-1.amazonaws.com/logo.png" alt="Logo" width="100">
                
        <p>Toto je automatický e-mail, prosím neodpovídejte.</p>
                
        </body>
        </html>
        """;

}
