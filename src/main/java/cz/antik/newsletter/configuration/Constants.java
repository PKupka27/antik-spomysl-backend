package cz.antik.newsletter.configuration;

public class Constants {

    public static String STYLE = "<style>\n" +
            "\t#wrapper {\n" +
            "    width: 1500px;\n" +
            "    border: 1px solid black;\n" +
            "    overflow: hidden; /* will contain if #first is longer than #second */\n" +
            "}\n" +
            "#first {\n" +
            "\tpadding: 20px 20px 20px 20px;\n" +
            "    /*width: 350px;*/\n" +
            "    float:left; /* add this */\n" +
            "    border: 1px solid red;\n" +
            "text-align: center;" +
            "}\n" +
            "#second {\n" +
            "    border: 1px solid green;\n" +
            "    overflow: hidden; /* if you don't want #second to wrap below #first */\n" +
            "}\n" +
            "\n" +
            "img {  \n" +
            "object-fit: cover;  \n" +
            "}  \n" +
            "</style>";

    public static String styleProduct = "<div style=\"padding: 20px 20px 20px 20px;\n" +
            "    float:left;\n" +
            "    margin: 20px 20px 20px 20px;" +
            "    border: 1px solid grey;\n" +
            "    color: grey;\n" +
            "    text-align: center;\">";

}
