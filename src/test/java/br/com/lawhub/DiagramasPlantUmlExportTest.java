package br.com.lawhub;

import net.sourceforge.plantuml.FileFormat;
import net.sourceforge.plantuml.FileFormatOption;
import net.sourceforge.plantuml.SourceStringReader;
import net.sourceforge.plantuml.core.DiagramDescription;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class DiagramasPlantUmlExportTest {

    @Test
    @DisplayName("UML - Deve compilar todos os 9 diagramas PlantUML atualizados em SVG e PNG sem erros de sintaxe")
    void deveGerarSvgEPngDeTodosOsDiagramasUml() throws Exception {
        System.setProperty("PLANTUML_LIMIT_SIZE", "12288");
        Path pastaDiagramas = Paths.get("docs", "diagramas");
        assertTrue(Files.isDirectory(pastaDiagramas), "Diretório docs/diagramas deve existir");

        List<Path> arquivosPuml;
        try (Stream<Path> stream = Files.list(pastaDiagramas)) {
            arquivosPuml = stream
                    .filter(p -> p.getFileName().toString().endsWith(".puml"))
                    .sorted()
                    .toList();
        }

        assertEquals(9, arquivosPuml.size(), "Devem existir exatamente os 9 diagramas PlantUML obrigatórios");

        for (Path puml : arquivosPuml) {
            String fonte = Files.readString(puml, StandardCharsets.UTF_8);
            String nomeBase = puml.getFileName().toString().replace(".puml", "");

            // Exporta SVG vetorial
            SourceStringReader readerSvg = new SourceStringReader(fonte);
            try (ByteArrayOutputStream svgOut = new ByteArrayOutputStream()) {
                DiagramDescription desc = readerSvg.outputImage(svgOut, new FileFormatOption(FileFormat.SVG));
                assertNotNull(desc, "Descrição nula para " + nomeBase);
                assertFalse(desc.getDescription().toLowerCase().contains("error"),
                        "Erro de sintaxe PlantUML em " + nomeBase + ": " + desc.getDescription());
                byte[] svgBytes = svgOut.toByteArray();
                String svgTexto = new String(svgBytes, StandardCharsets.UTF_8);
                assertFalse(svgTexto.contains("Syntax Error"), "SVG contém Syntax Error em " + nomeBase);
                Files.write(pastaDiagramas.resolve(nomeBase + ".svg"), svgBytes);
            }

            // Exporta PNG de alta resolução
            SourceStringReader readerPng = new SourceStringReader(fonte);
            try (ByteArrayOutputStream pngOut = new ByteArrayOutputStream()) {
                DiagramDescription descPng = readerPng.outputImage(pngOut, new FileFormatOption(FileFormat.PNG));
                assertNotNull(descPng);
                assertFalse(descPng.getDescription().toLowerCase().contains("error"),
                        "Erro ao exportar PNG de " + nomeBase + ": " + descPng.getDescription());
                byte[] pngBytes = pngOut.toByteArray();
                assertTrue(pngBytes.length > 2000, "PNG gerado muito pequeno para " + nomeBase);
                Files.write(pastaDiagramas.resolve(nomeBase + ".png"), pngBytes);
            }
        }
    }
}
