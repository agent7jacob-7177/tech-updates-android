Last spring I wanted to know how cold it gets in the corner of the garden where the tomatoes grow. A shop-bought weather station costs more than the tomatoes ever will, so I built a small one instead. It reads the temperature, the humidity, the air pressure and the wind, and it has now been running for eleven months on the same two AA batteries.

This is a write-up of what worked, what did not, and the numbers I measured along the way.

## Sleeping most of the time

The whole trick is that the station is asleep almost all the time. A tiny low-power board wakes up once every five minutes, takes its readings, sends one short radio message to the receiver in the kitchen, and goes back to sleep. The awake part lasts about 400 milliseconds.

While asleep, the board draws less than 8 microamps. While awake it draws about 15 milliamps, mostly for the radio. Averaged over a day that comes to roughly 30 microamps, which is why two ordinary batteries can last longer than a year.

The wind sensor was the hardest part. A spinning cup anemometer needs to be counted all the time, but a processor that counts all the time never sleeps. I solved it with a small magnet and a reed switch that wake the board on each turn, and a little counter chip that remembers the turns while the board sleeps.

## The parts

Nothing here is rare or expensive. The list is short:

- a low-power microcontroller board with a built-in radio
- a combined temperature, humidity and pressure sensor
- a reed switch, a magnet and three printed cups for the wind
- a tiny solar cell on the roof, which only trickles a little charge into the batteries
- a printed housing with slits in the sides, so air can pass but rain cannot

The solar cell is not really needed. In my numbers it adds about ten percent to the battery life, mostly in summer. I kept it because it makes the little roof look nice.

## What went wrong

The first version read two degrees too warm in the afternoon. The housing was sitting in the sun, and the sensor was measuring the plastic more than the air. A white housing and a gap between the board and the wall fixed it.

The second problem was dew. In the early morning the humidity sensor sat at one hundred percent for an hour or two. That is correct, since it really was that damp, but the readings looked broken at first. I now smooth them over three samples.

## What I would change

I would add a rain gauge, and I would put the receiver on a screen that is always on. For now a small display in the kitchen shows the last reading and a line for the last day, and that is enough to decide whether the tomatoes need a blanket tonight.

The code and the housing files are on the project page. If you build one, I would love to hear how long your batteries last.
