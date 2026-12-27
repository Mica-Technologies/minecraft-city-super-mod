package com.micatechnologies.minecraft.csm.tools;

import com.micatechnologies.minecraft.csm.tools.tool_framework.CsmLayout;
import com.micatechnologies.minecraft.csm.tools.tool_framework.CsmToolUtility;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

public class LangFileSortTool
{
    private static final String LANG_FILE_EXTENSION = ".lang";

    public static void main( String[] args ) {

        CsmToolUtility.doToolExecuteWrapped( "CSM Lang File Sorting Tool", args, ( devEnvironmentPath ) -> {
            // Sort lang files
            sortLangFiles( devEnvironmentPath );
        } );
    }

    /**
     * Sorts every lang file in the repository, each in place.
     *
     * <p>Core and every module ship their own share of each locale's lang file under the same
     * {@code assets/csm/lang} path, and the game merges them. Sorting only Core's would leave the
     * other nine unsorted and would say nothing about it.
     *
     * @param devEnvironmentPath the development environment root
     *
     * @throws Exception if a lang file could not be read or written
     */
    public static void sortLangFiles( File devEnvironmentPath ) throws Exception {
        CsmLayout layout = new CsmLayout( devEnvironmentPath );
        List< File > langFiles = layout.allLangFiles();
        if ( langFiles.isEmpty() ) {
            System.err.println( "No " + LANG_FILE_EXTENSION + " files found in any source tree." );
            return;
        }
        for ( File langFile : langFiles ) {
            sortLangFile( langFile );
            System.out.println( "  Sorted " + langFile.getPath() );
        }
        System.out.println( "Sorted " + langFiles.size() + " lang file(s) across "
                                    + layout.assetDirs( "lang" ).size() + " source tree(s)." );
    }

    /**
     * Sorts one lang file by key. A comment or blank line stays above the entry it was written above, and one after the
     * last entry stays at the end. The result is written beside the file and checked before it replaces it, so a failed
     * run leaves the original as it was.
     *
     * @param langFile the lang file to sort
     *
     * @throws Exception if the lang file could not be read or written
     */
    public static void sortLangFile( File langFile ) throws Exception {
        Path target = langFile.toPath();
        String original = Files.readString( target );
        String sorted = sortLangText( original );

        // Sorting may only move lines
        List< String > before = original.lines().sorted().collect( Collectors.toList() );
        Path temp = target.resolveSibling( langFile.getName() + ".tmp" );
        try {
            Files.writeString( temp, sorted );
            if ( !Files.readString( temp ).lines().sorted().collect( Collectors.toList() ).equals( before ) ) {
                throw new IllegalStateException( "Sorting would lose or change lines of " + langFile );
            }
            Files.move( temp, target, StandardCopyOption.REPLACE_EXISTING );
        }
        finally {
            Files.deleteIfExists( temp );
        }
    }

    /**
     * Returns the text of a lang file with its entries sorted by key, keeping its line endings and whether it ends with
     * one.
     *
     * @param text the text of the lang file
     *
     * @return the sorted text
     */
    static String sortLangText( String text ) {
        String newline = text.contains( "\r\n" ) ? "\r\n" : "\n";
        // Each entry with the comment and blank lines above it
        List< List< String > > entries = new ArrayList<>();
        List< String > pending = new ArrayList<>();
        for ( String line : text.lines().collect( Collectors.toList() ) ) {
            pending.add( line );
            if ( !line.isBlank() && !line.startsWith( "#" ) ) {
                entries.add( pending );
                pending = new ArrayList<>();
            }
        }
        // Stable, so of two lines for one key the later still wins
        entries.sort( Comparator.comparing( entry -> keyOf( entry.get( entry.size() - 1 ) ) ) );

        List< String > lines = new ArrayList<>();
        entries.forEach( lines::addAll );
        lines.addAll( pending );
        return String.join( newline, lines ) + ( text.endsWith( "\n" ) ? newline : "" );
    }

    private static String keyOf( String entryLine ) {
        int equals = entryLine.indexOf( '=' );
        return equals < 0 ? entryLine : entryLine.substring( 0, equals );
    }
}
