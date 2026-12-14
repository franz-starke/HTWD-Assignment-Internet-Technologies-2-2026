package reedsolomon;

import java.util.Arrays;

public class ReedSolomonTest {

    public static void main(String[] args) throws ReedSolomonException {

        int[] codeword = {0, 6, 3, 2, 0, 0, 0}; // 86320

        GenericGF field = new GenericGF(0xB, 8, 1);
        ReedSolomonEncoder encoder = new ReedSolomonEncoder(field);
        encoder.encode(codeword, 2);

        int[] originalCodeword = codeword.clone();
        int[] erasedCodeword = codeword.clone();

        erasedCodeword[0] = 0;
        erasedCodeword[2] = 0;

        int[] erasures = {
                codeword.length - 1 - 0,
                codeword.length - 1 - 2
        };

        int[] receivedCodeword = erasedCodeword.clone();

        ReedSolomonDecoder decoder = new ReedSolomonDecoder(field, 1);
        decoder.decode(erasedCodeword, 2, erasures);

        System.out.println("Information word: " + Arrays.toString(Arrays.copyOf(codeword, 5)));
        System.out.println("Codeword: " + Arrays.toString(originalCodeword));
        System.out.println("Codeword with erasure: " + Arrays.toString(erasedCodeword));
        System.out.println("Received codeword: " + Arrays.toString(receivedCodeword));
        System.out.println("Corrected codeword: " + Arrays.toString(erasedCodeword));
        System.out.println("Correction successfully: " + Arrays.equals(originalCodeword, erasedCodeword));
    }
}