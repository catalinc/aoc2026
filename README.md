# Advent of Code 2026 (Java)

Solutions in plain Java: no build tool, each day is a single runnable file. Requires Java 22+.

## Usage

Put your puzzle input in `input/dayN.txt`, then:

```sh
java Day1.java                          # uses input/day1.txt
java Day1.java input/day1-example.txt   # any other input file
```

## Layout

- `DayN.java`: both parts for day N
- `Aoc.java`: input helpers (`text`, `lines`, `longs`) and answer printing
- `input/`: puzzle inputs; personal `dayN.txt` files are git-ignored, `*-example.txt` are committed
