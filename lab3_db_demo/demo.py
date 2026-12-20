"""Local SQLite snapshot demonstration. No network services are used."""
import sqlite3
import tempfile
from pathlib import Path


def main():
    with tempfile.TemporaryDirectory() as directory:
        primary = sqlite3.connect(Path(directory) / 'primary.db')
        replica = sqlite3.connect(Path(directory) / 'replica.db')
        try:
            primary.execute('CREATE TABLE bookings (id INTEGER PRIMARY KEY, destination TEXT, guests INTEGER)')
            primary.executemany('INSERT INTO bookings VALUES (?, ?, ?)', [(1, 'Da Nang', 2), (2, 'Hue', 3)])
            primary.commit()
            primary.backup(replica)
            primary.execute('INSERT INTO bookings VALUES (?, ?, ?)', (3, 'Ha Noi', 1))
            primary.commit()
            query = 'SELECT * FROM bookings ORDER BY id'
            print('Primary after write:', primary.execute(query).fetchall())
            print('Replica before snapshot:', replica.execute(query).fetchall())
            primary.backup(replica)
            rows = replica.execute(query).fetchall()
            print('Replica after snapshot:', rows)
            assert rows == primary.execute(query).fetchall()
            print('PASS: snapshot matches primary. Copy is manual.')
        finally:
            replica.close()
            primary.close()


if __name__ == '__main__':
    main()
