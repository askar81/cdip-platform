package com.cdip.producer.adapter.ccda;

import java.io.ByteArrayInputStream;
import java.io.IOException;

import javax.xml.XMLConstants;
import javax.xml.namespace.NamespaceContext;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathFactory;

import org.w3c.dom.Document;
import org.xml.sax.SAXException;

import java.util.Iterator;
import java.util.Map;

/** A hardened (no external entities/DTDs - this XML is untrusted input) DOM + XPath pair, with the
 * one namespace every C-CDA document declares on its root pre-bound as prefix {@code hl7}. */
final class CcdaXml {

    private static final String HL7_NS = "urn:hl7-org:v3";

    private CcdaXml() {
    }

    static Document parse(byte[] content) throws ParserConfigurationException, SAXException, IOException {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setExpandEntityReferences(false);
        factory.setNamespaceAware(true);
        DocumentBuilder builder = factory.newDocumentBuilder();
        return builder.parse(new ByteArrayInputStream(content));
    }

    static XPath xpath() {
        XPath xpath = XPathFactory.newInstance().newXPath();
        xpath.setNamespaceContext(new NamespaceContext() {
            private final Map<String, String> prefixes = Map.of("hl7", HL7_NS);

            @Override
            public String getNamespaceURI(String prefix) {
                return prefixes.getOrDefault(prefix, XMLConstants.NULL_NS_URI);
            }

            @Override
            public String getPrefix(String namespaceURI) {
                return HL7_NS.equals(namespaceURI) ? "hl7" : null;
            }

            @Override
            public Iterator<String> getPrefixes(String namespaceURI) {
                return prefixes.keySet().iterator();
            }
        });
        return xpath;
    }
}
