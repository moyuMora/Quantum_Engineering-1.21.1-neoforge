package com.moyumora.quantum_engineering.network;

import java.math.BigInteger;

public record Fraction(BigInteger numerator, BigInteger denominator) {
    public static final Fraction ONE = new Fraction(BigInteger.ONE, BigInteger.ONE);
    public static final Fraction ZERO = new Fraction(BigInteger.ZERO, BigInteger.ONE);

    public Fraction {
        if (denominator.signum() <= 0 || numerator.signum() < 0) throw new IllegalArgumentException("Invalid probability");
        BigInteger gcd = numerator.gcd(denominator);
        numerator = numerator.divide(gcd);
        denominator = denominator.divide(gcd);
    }

    public Fraction add(Fraction other) {
        return new Fraction(numerator.multiply(other.denominator).add(other.numerator.multiply(denominator)),
                denominator.multiply(other.denominator));
    }

    public Fraction divide(int count) {
        return new Fraction(numerator, denominator.multiply(BigInteger.valueOf(count)));
    }

    public static Fraction parse(String value) {
        String[] parts = value.split("/", -1);
        if (parts.length != 2) throw new IllegalArgumentException("Invalid fraction");
        return new Fraction(new BigInteger(parts[0]), new BigInteger(parts[1]));
    }

    @Override
    public String toString() { return numerator + "/" + denominator; }
}
