package com.cdip.producer.adapter.ccda;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathConstants;

import org.w3c.dom.Document;
import org.w3c.dom.NodeList;

import com.cdip.common.event.CanonicalEvent;
import com.cdip.common.event.SourceFormat;
import com.cdip.producer.adapter.AdapterContext;
import com.cdip.producer.adapter.AdapterOutcome;
import com.cdip.producer.adapter.AdapterRejection;
import com.cdip.producer.adapter.FormatAdapter;

/**
 * STR-07/08 (C-CDA): STR-07 is well-formed XML with a {@code ClinicalDocument} root; STR-08 is a
 * parsed document that still has no {@code recordTarget/patientRole/patient} - every canonical
 * event needs one, so there is nothing to map. One document is one canonical event
 * (see {@link CcdaCanonicalMapper}).
 */
public final class CcdaAdapter implements FormatAdapter {

    private final CcdaCanonicalMapper mapper = new CcdaCanonicalMapper();

    @Override
    public SourceFormat format() {
        return SourceFormat.CCDA;
    }

    @Override
    public AdapterOutcome adapt(byte[] content, AdapterContext context) {
        Document document;
        try {
            document = CcdaXml.parse(content);
        } catch (Exception e) {
            return reject("STR-07", "Content is not a well-formed C-CDA document (" + e.getClass().getSimpleName()
                    + ")", content);
        }

        try {
            XPath xpath = CcdaXml.xpath();
            if (!"ClinicalDocument".equals(document.getDocumentElement().getLocalName())) {
                return reject("STR-07", "Root element is not ClinicalDocument", content);
            }
            NodeList patient = (NodeList) xpath.evaluate(
                    "/hl7:ClinicalDocument/hl7:recordTarget/hl7:patientRole/hl7:patient", document,
                    XPathConstants.NODESET);
            if (patient.getLength() == 0) {
                return reject("STR-08", "No recordTarget/patientRole/patient found in the document", content);
            }

            String trackingId = UUID.nameUUIDFromBytes(
                            (context.sourceFileId() + "|1|" + new String(content, StandardCharsets.UTF_8))
                                    .getBytes(StandardCharsets.UTF_8))
                    .toString();
            CanonicalEvent event = mapper.map(document, context, trackingId, "1");
            return new AdapterOutcome(List.of(event), List.of());
        } catch (Exception e) {
            return reject("STR-07", "Could not map the document (" + e.getClass().getSimpleName() + ")", content);
        }
    }

    private static AdapterOutcome reject(String ruleId, String message, byte[] content) {
        String text = new String(content, StandardCharsets.UTF_8);
        return new AdapterOutcome(List.of(), List.of(new AdapterRejection(ruleId, "1", message,
                text.length() <= 2000 ? text : text.substring(0, 2000))));
    }
}
