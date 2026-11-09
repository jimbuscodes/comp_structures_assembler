package datastructs;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

public final class LitTab {
    
    public static final class Literal{
        public final String name;
        public final String hex;
        public final int length;
        public Integer address;

        Literal(String name, String hex, int length){
            this.name = name;
            this.hex = hex;
            this.length = length;
        }
    }

    public static final LinkedHashMap<String, Literal> LITTAB = new LinkedHashMap<>();

    private LitTab() {}

    public static Literal parse(String operand){
        if (operand == null || operand.length() < 5 || operand.charAt(0) != '='){
            return null;
        }

        char type = Character.toUpperCase(operand.charAt(1));

        if((type != 'X' && type != 'C') || operand.charAt(2) != '\'' || operand.charAt(operand.length()-1) !='\''){
            return null;
        }

        String body = operand.substring(3, operand.length() -1);

        if (body.isEmpty() || body.contains("'")){
            return null;
        }

        if (type == 'X'){
            if (!body.matches("(?i)([0-9A-F]{2})+")){
                return null;
            }

            String hex = body.toUpperCase();
            
            return new Literal("=C'" + body + "'", hex.toString(), hex.length() / 2);
        }

        StringBuilder hex = new StringBuilder();

        for (char ch : body.toCharArray()){
            hex.append(String.format("%02X", (int) ch & 0xFF));
        }

        return new Literal("=C'" + body + "'", hex.toString(), body.length());
    }

    public static boolean add(String operand){
        Literal lit = parse(operand);

        if (lit == null){
            return false;
        } else {
            LITTAB.putIfAbsent(lit.name, lit);
            return true;
        }
    }

    public static List<Literal> assignAddress(int locctr){
        List<Literal> placed = new ArrayList<>();

        for (Literal lit : LITTAB.values()){
            if (lit.address == null){
                lit.address = locctr;
                locctr += lit.length;
                placed.add(lit);
            }
        }

        return placed;
    }

    public static Integer getAddress(String name){
        Literal lit = LITTAB.get(name);

        if (lit == null){
            return null;
        } else {
            return lit.address;
        }
    }
}
