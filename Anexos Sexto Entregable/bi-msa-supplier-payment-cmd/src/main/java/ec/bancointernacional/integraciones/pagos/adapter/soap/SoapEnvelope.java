package ec.bancointernacional.integraciones.pagos.adapter.soap;

import java.io.ByteArrayInputStream;
import java.io.StringWriter;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.stream.XMLOutputFactory;
import org.w3c.dom.Element;
import org.xml.sax.helpers.DefaultHandler;

final class SoapEnvelope {

    private static final String SOAP = "http://schemas.xmlsoap.org/soap/envelope/";
    private static final String CORE = "urn:bi:demo:core";

    private SoapEnvelope() {}

    static String write(String operation, Map<String, String> fields) {
        try {
            var buffer = new StringWriter();
            var xml = XMLOutputFactory.newFactory().createXMLStreamWriter(buffer);
            xml.writeStartDocument("UTF-8", "1.0");
            xml.writeStartElement("soap", "Envelope", SOAP);
            xml.writeNamespace("soap", SOAP);
            xml.writeNamespace("core", CORE);
            xml.writeStartElement("soap", "Body", SOAP);
            xml.writeStartElement("core", operation, CORE);
            for (var field : fields.entrySet()) {
                xml.writeStartElement("core", field.getKey(), CORE);
                xml.writeCharacters(field.getValue());
                xml.writeEndElement();
            }
            xml.writeEndDocument();
            xml.close();
            return buffer.toString();
        } catch (Exception error) {
            throw new IllegalStateException("No se pudo formar el mensaje SOAP");
        }
    }

    static Map<String, String> read(byte[] content, String operation) {
        try {
            var factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            var builder = factory.newDocumentBuilder();
            builder.setErrorHandler(new DefaultHandler());
            var document = builder.parse(new ByteArrayInputStream(content));
            var bodies = document.getDocumentElement().getElementsByTagNameNS(SOAP, "Body");
            if (bodies.getLength() != 1 || !(bodies.item(0) instanceof Element body)) {
                throw new IllegalArgumentException();
            }
            var operations = body.getElementsByTagNameNS(CORE, operation);
            if (operations.getLength() != 1) {
                throw new IllegalArgumentException();
            }
            var fields = new LinkedHashMap<String, String>();
            for (var node = operations.item(0).getFirstChild(); node != null; node = node.getNextSibling()) {
                if (node instanceof Element element && CORE.equals(element.getNamespaceURI())) {
                    fields.put(element.getLocalName(), element.getTextContent());
                }
            }
            return fields;
        } catch (Exception error) {
            throw new IllegalArgumentException("Respuesta o solicitud SOAP inválida");
        }
    }
}
