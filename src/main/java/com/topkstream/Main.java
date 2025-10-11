//package com.topkstream;
//
//import org.apache.commons.cli.*;
//import java.io.*;
//import java.util.*;
//
//public class Main {
//
//    public static void main(String[] args) {
//        Options options = new Options();
//
//        // Boolean flags
//        options.addOption("h", "help", false, "Show help");
//        options.addOption(null, "timings", false, "Output timings");
//        options.addOption(null, "statistics", false, "Output statistics");
//        options.addOption(null, "posfilter", false, "Use positional filter");
//        options.addOption(null, "nobatch", false, "Disable batch insert");
//        options.addOption(null, "optorder", false, "Order tokens optimally");
//        options.addOption(null, "bruteforce", false, "Use brute force");
//        options.addOption(null, "whitespace", false, "Tokenize by whitespace");
//        options.addOption(null, "version", false, "Show version");
//
//        // Options with arguments
//        options.addOption("k", true, "k value");
//        options.addOption(null, "windowsize", true, "Window size");
//        options.addOption(null, "input", true, "Input file");
//        options.addOption(null, "qgram", true, "Q-gram length");
//        options.addOption(null, "preprocwindow", true, "Preprocessing window");
//        options.addOption(null, "persettiming", true, "Per-set timing file");
//        options.addOption(null, "report-topk", true, "Report top-k file");
//        options.addOption(null, "report-only", true, "Report only N pairs");
//        options.addOption(null, "batchsize", true, "Batch size (static only)");
//        options.addOption(null, "skyband", true, "Skyband type (base/gen/opt)");
//
//        try {
//            CommandLineParser parser = new DefaultParser();
//            CommandLine cmd = parser.parse(options, args);
//
//            if (cmd.hasOption("help")) {
//                printHelp(options);
//                return;
//            }
//
//            if (cmd.hasOption("version")) {
//                System.out.println("TopKStream Java 1.0");
//                return;
//            }
//
//            String[] remaining = cmd.getArgs();
//            if (remaining.length < 4) {
//                System.err.println("Error: Missing required arguments");
//                printHelp(options);
//                System.exit(1);
//            }
//
//            String algorithm = remaining[0];
//            String inputFile = remaining[1];
//            int k = Integer.parseInt(remaining[2]);
//            double windowSize = Double.parseDouble(remaining[3]);
//
//            String perSetTiming = cmd.getOptionValue("persettiming", "");
//            String reportFile = cmd.getOptionValue("report-topk", "");
//            int reportOnly = cmd.hasOption("report-only") ?
//                    Integer.parseInt(cmd.getOptionValue("report-only")) : k;
//
//            TopKReporter reporter = new TopKReporter(reportFile, reportOnly, k);
//
//            Algorithm algo;
//            if (algorithm.equals("topkstream_static")) {
//                long batchSize = cmd.hasOption("batchsize") ?
//                        Long.parseLong(cmd.getOptionValue("batchsize")) : 1;
//                algo = new TopKStreamStatic(k, windowSize, reporter, batchSize, perSetTiming);
//            } else if (algorithm.equals("topkstream")) {
//                algo = new TopKStream(k, windowSize, reporter, perSetTiming,
//                        cmd.hasOption("posfilter"),
//                        cmd.hasOption("nobatch"),
//                        cmd.hasOption("optorder"),
//                        cmd.hasOption("bruteforce"),
//                        cmd.getOptionValue("skyband", "opt"));
//            } else {
//                System.err.println("Unknown algorithm: " + algorithm);
//                System.exit(1);
//                return;
//            }
//
//            Tokenizer tokenizer;
//            if (cmd.hasOption("qgram")) {
//                tokenizer = new QGramTokenizer(Integer.parseInt(cmd.getOptionValue("qgram")));
//            } else if (cmd.hasOption("whitespace")) {
//                tokenizer = new WhitespaceTokenizer();
//            } else {
//                tokenizer = new IntegerTokenizer();
//            }
//
//            int preprocWindow = cmd.hasOption("preprocwindow") ?
//                    Integer.parseInt(cmd.getOptionValue("preprocwindow")) : Integer.MAX_VALUE;
//
//            Timing timings = new Timing();
//            timings.start("commonprepare");
//
//            System.out.println("Preprocessing Input...");
//            System.out.println("running algorithm " + algorithm + " with k = " + k +
//                    ", windowsize = " + windowSize);
//
//            try (BufferedReader reader = new BufferedReader(new FileReader(inputFile))) {
//                String line;
//                int processed = 0;
//
//                while ((line = reader.readLine()) != null) {
//                    String[] parts = line.trim().split("\\s+", 2);
//                    if (parts.length < 1) continue;
//
//                    double timestamp = Double.parseDouble(parts[0]);
//                    String content = parts.length > 1 ? parts[1] : "";
//
//                    tokenizer.setTime(timestamp, windowSize);
//                    List<Long> tokens = tokenizer.tokenize(content);
//
//                    if (tokens.isEmpty()) continue;
//
//                    Record record = new Record(tokens, timestamp);
//                    algo.addRecord(record);
//                    processed++;
//
//                    if (processed >= preprocWindow) {
//                        timings.stop("commonprepare");
//                        timings.start("dojoin");
//                        algo.contJoin();
//                        timings.stop("dojoin");
//                        timings.start("commonprepare");
//                        processed = 0;
//                    }
//                }
//
//                if (processed > 0) {
//                    timings.stop("commonprepare");
//                    timings.start("dojoin");
//                    algo.contJoin();
//                    timings.stop("dojoin");
//                }
//            }
//
//            if (cmd.hasOption("statistics")) {
//                System.out.println(algo.getStatistics());
//            }
//
//            if (cmd.hasOption("timings")) {
//                System.out.println(timings);
//            }
//
//            algo.close();
//            reporter.close();
//
//        } catch (Exception e) {
//            System.err.println("Error: " + e.getMessage());
//            e.printStackTrace();
//            System.exit(1);
//        }
//    }
//
//    private static void printHelp(Options options) {
//        HelpFormatter formatter = new HelpFormatter();
//        formatter.printHelp("topkstream <algorithm> <input> <k> <windowsize>",
//                "\nOptions:", options,
//                "\nAlgorithms: topkstream, topkstream_static\n" +
//                        "Example: topkstream input.txt 10 5.0 --posfilter --statistics\n");
//    }
//}




package com.topkstream;

import org.apache.commons.cli.*;
import java.io.*;
import java.util.*;

public class Main {

    public static void main(String[] args) {
        Options options = new Options();

        // Boolean flags
        options.addOption("h", "help", false, "Show help");
        options.addOption(null, "timings", false, "Output timings");
        options.addOption(null, "statistics", false, "Output statistics");
        options.addOption(null, "posfilter", false, "Use positional filter");
        options.addOption(null, "nobatch", false, "Disable batch insert");
        options.addOption(null, "optorder", false, "Order tokens optimally");
        options.addOption(null, "bruteforce", false, "Use brute force");
        options.addOption(null, "whitespace", false, "Tokenize by whitespace");
        options.addOption(null, "version", false, "Show version");

        // Options with arguments
        options.addOption(null, "windowsize", true, "Window size");
        options.addOption(null, "input", true, "Input file");
        options.addOption(null, "qgram", true, "Q-gram length");
        options.addOption(null, "preprocwindow", true, "Preprocessing window");
        options.addOption(null, "persettiming", true, "Per-set timing file");
        options.addOption(null, "report-topk", true, "Report top-k file");
        options.addOption(null, "report-only", true, "Report only N pairs");
        options.addOption(null, "batchsize", true, "Batch size (static only)");
        options.addOption(null, "skyband", true, "Skyband type (base/gen/opt)");
        options.addOption("k", true, "k value");

        try {
            CommandLineParser parser = new DefaultParser();
            CommandLine cmd = parser.parse(options, args);

            if (cmd.hasOption("help")) {
                printHelp(options);
                return;
            }

            if (cmd.hasOption("version")) {
                System.out.println("TopKStream Java 1.0");
                return;
            }

            // Get positional arguments (algorithm, input, k, windowsize)
            String[] remaining = cmd.getArgs();
            if (remaining.length < 4) {
                System.err.println("Error: Required format: <algorithm> <input> <k> <windowsize>");
                System.err.println("Example: topkstream input.txt 10 5.0 --statistics");
                printHelp(options);
                System.exit(1);
            }

            String algorithm = remaining[0];
            String inputFile = remaining[1];
            int k;
            double windowSize;

            try {
                k = Integer.parseInt(remaining[2]);
                windowSize = Double.parseDouble(remaining[3]);
            } catch (NumberFormatException e) {
                System.err.println("Error: k must be an integer and windowsize must be a number");
                System.err.println("Given: k=" + remaining[2] + ", windowsize=" + remaining[3]);
                System.exit(1);
                return;
            }

            String perSetTiming = cmd.getOptionValue("persettiming", "");
            String reportFile = cmd.getOptionValue("report-topk", "");
            int reportOnly = cmd.hasOption("report-only") ?
                    Integer.parseInt(cmd.getOptionValue("report-only")) : k;

            TopKReporter reporter = new TopKReporter(reportFile, reportOnly, k);

            Algorithm algo;
            if (algorithm.equals("topkstream_static")) {
                long batchSize = cmd.hasOption("batchsize") ?
                        Long.parseLong(cmd.getOptionValue("batchsize")) : 1;
                algo = new TopKStreamStatic(k, windowSize, reporter, batchSize, perSetTiming);
            } else if (algorithm.equals("topkstream")) {
                algo = new TopKStream(k, windowSize, reporter, perSetTiming,
                        cmd.hasOption("posfilter"),
                        cmd.hasOption("nobatch"),
                        cmd.hasOption("optorder"),
                        cmd.hasOption("bruteforce"),
                        cmd.getOptionValue("skyband", "opt"));
            } else {
                System.err.println("Unknown algorithm: " + algorithm);
                System.err.println("Valid algorithms: topkstream, topkstream_static");
                System.exit(1);
                return;
            }

            Tokenizer tokenizer;
            if (cmd.hasOption("qgram")) {
                tokenizer = new QGramTokenizer(Integer.parseInt(cmd.getOptionValue("qgram")));
            } else if (cmd.hasOption("whitespace")) {
                tokenizer = new WhitespaceTokenizer();
            } else {
                tokenizer = new IntegerTokenizer();
            }

            int preprocWindow = cmd.hasOption("preprocwindow") ?
                    Integer.parseInt(cmd.getOptionValue("preprocwindow")) : Integer.MAX_VALUE;

            Timing timings = new Timing();
            timings.start("commonprepare");

            System.out.println("Preprocessing Input...");
            System.out.println("running algorithm " + algorithm + " with k = " + k +
                    ", windowsize = " + windowSize);

            try (BufferedReader reader = new BufferedReader(new FileReader(inputFile))) {
                String line;
                int processed = 0;

                while ((line = reader.readLine()) != null) {
                    line = line.trim();
                    if (line.isEmpty()) continue;

                    String[] parts = line.split("\\s+", 2);
                    if (parts.length < 1) continue;

                    double timestamp = Double.parseDouble(parts[0]);
                    String content = parts.length > 1 ? parts[1] : "";

                    tokenizer.setTime(timestamp, windowSize);
                    List<Long> tokens = tokenizer.tokenize(content);

                    if (tokens.isEmpty()) continue;

                    Record record = new Record(tokens, timestamp);
                    algo.addRecord(record);
                    processed++;

                    if (processed >= preprocWindow) {
                        timings.stop("commonprepare");
                        timings.start("dojoin");
                        algo.contJoin();
                        timings.stop("dojoin");
                        timings.start("commonprepare");
                        processed = 0;
                    }
                }

                if (processed > 0) {
                    timings.stop("commonprepare");
                    timings.start("dojoin");
                    algo.contJoin();
                    timings.stop("dojoin");
                }
            } catch (FileNotFoundException e) {
                System.err.println("Error: Input file not found: " + inputFile);
                System.exit(1);
            }

            if (cmd.hasOption("statistics")) {
                System.out.println(algo.getStatistics());
            }

            if (cmd.hasOption("timings")) {
                System.out.println(timings);
            }

            algo.close();
            reporter.close();

        } catch (ParseException e) {
            System.err.println("Error parsing command line: " + e.getMessage());
            printHelp(options);
            System.exit(1);
        } catch (Exception e) {
            System.err.println("Error: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }

    private static void printHelp(Options options) {
        HelpFormatter formatter = new HelpFormatter();
        System.out.println("\nUsage: topkstream <algorithm> <input> <k> <windowsize> [options]");
        System.out.println("\nAlgorithms:");
        System.out.println("  topkstream         - Streaming algorithm");
        System.out.println("  topkstream_static  - Static/batch algorithm");
        System.out.println("\nOptions:");
        formatter.printOptions(new PrintWriter(System.out, true), 80, options, 2, 4);
        System.out.println("\nExamples:");
        System.out.println("  topkstream input.txt 10 5.0 --statistics");
        System.out.println("  topkstream input.txt 10 5.0 --posfilter --optorder --skyband opt");
        System.out.println("  topkstream_static input.txt 10 5.0 --batchsize 100 --statistics");
    }
}