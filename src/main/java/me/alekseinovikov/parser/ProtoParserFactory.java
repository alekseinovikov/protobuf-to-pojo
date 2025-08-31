package me.alekseinovikov.parser;

public class ProtoParserFactory {
    private ProtoParserFactory() {
    }

    public static ProtoParser simple() {
        return new SimpleProtoParser();
    }
}
