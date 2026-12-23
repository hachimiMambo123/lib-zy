package com.twd.doccenter.module.search.service;

import com.twd.doccenter.module.search.entity.DocSearchChunk;
import com.twd.doccenter.module.file.service.DocumentTextExtractor.SourceText;
import org.springframework.stereotype.Component;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

@Component
public class SearchTextChunker {
    public List<DocSearchChunk> split(Long documentId, Long versionId, List<SourceText> sources, String fingerprint) {
        List<DocSearchChunk> result = new ArrayList<>();
        List<SourceText> grouped = new ArrayList<>();
        StringBuilder pending = new StringBuilder();
        String first = "", last = "";
        for (SourceText source : sources) {
            if (source.text().isBlank()) continue;
            if (!pending.isEmpty() && pending.length()+source.text().length()+1 > 800) {
                grouped.add(new SourceText(first.equals(last) ? first : first+"–"+last,pending.toString()));
                pending.setLength(0);
            }
            if (pending.isEmpty()) first=source.location(); else pending.append('\n');
            last=source.location(); pending.append(source.text());
        }
        if (!pending.isEmpty()) grouped.add(new SourceText(first.equals(last) ? first : first+"–"+last,pending.toString()));
        for (SourceText source : grouped) {
            String value = source.text().trim();
            for (int start = 0; start < value.length();) {
                int end = Math.min(start + 800, value.length());
                if (end < value.length() && Character.isHighSurrogate(value.charAt(end-1))) end--;
                DocSearchChunk chunk = new DocSearchChunk();
                chunk.setDocumentId(documentId); chunk.setVersionId(versionId); chunk.setChunkNo(result.size());
                chunk.setChunkText(value.substring(start,end)); chunk.setLocator(source.location());
                chunk.setContentHash(hash(chunk.getChunkText())); chunk.setFingerprint(fingerprint); result.add(chunk);
                if (end == value.length()) break;
                start = end - 100;
                if (Character.isLowSurrogate(value.charAt(start))) start++;
            }
        }
        return result;
    }
    public static String hash(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (Exception ex) { throw new IllegalStateException("SHA-256 unavailable"); }
    }
}
