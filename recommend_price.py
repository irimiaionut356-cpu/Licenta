import pandas as pd
import mysql.connector
from sklearn.metrics.pairwise import cosine_similarity

def get_price_sim(barcode, db_config):
    try:
        conn = mysql.connector.connect(**db_config)
        cursor = conn.cursor(dictionary=True)

        cursor.execute("SELECT product_id, category FROM products WHERE barcode = %s", (barcode,))
        scanned_product = cursor.fetchone()
        if not scanned_product:
            return []

        scanned_product_id = scanned_product['product_id']
        category = scanned_product['category']

        cursor.execute("""
            SELECT MIN(value) AS min_price
            FROM prices
            WHERE product_id = %s
        """, (scanned_product_id,))
        scanned_price = cursor.fetchone()['min_price']

        if scanned_price is None:
            return []

        cursor.execute("""
            SELECT p.product_id, p.name, p.product_img, p.barcode,
                   MIN(pr.value) AS min_price
            FROM products p
            JOIN prices pr ON p.product_id = pr.product_id
            WHERE p.category = %s AND p.product_id != %s
            GROUP BY p.product_id, p.name, p.product_img, p.barcode
        """, (category, scanned_product_id))

        candidates = cursor.fetchall()
        conn.close()

        for c in candidates:
            c['price_diff'] = abs(c['min_price'] - scanned_price)

        sorted_candidates = sorted(candidates, key=lambda x: x['price_diff'])[:3]

        return [
            {
                'name': c['name'],
                'barcode': c['barcode'],
                'product_img': c['product_img'],
                'price_difference': round(c['price_diff'], 2)
            }
            for c in sorted_candidates
        ]

    except Exception as e:
        print("Error in get_price_sim:", e)
        return []

def get_price_sim_matrix(df, db_config):
    try:
        product_ids = [int(pid) for pid in df['product_id'].unique()]
        if not product_ids:
            return pd.DataFrame()

        conn = mysql.connector.connect(**db_config)
        cursor = conn.cursor(dictionary=True)

        format_ids = ','.join(['%s'] * len(product_ids))

        cursor.execute(
            f"""
            SELECT product_id, AVG(value) AS avg_price
            FROM prices
            WHERE product_id IN ({format_ids})
            GROUP BY product_id
            """,
            tuple(product_ids)
        )

        price_data = cursor.fetchall()
        conn.close()

        price_df = pd.DataFrame(price_data).set_index('product_id')
        price_df = price_df.reindex(product_ids).fillna(price_df['avg_price'].mean())

        values = price_df[['avg_price']].to_numpy()
        similarity = cosine_similarity(values)

        return pd.DataFrame(similarity, index=product_ids, columns=product_ids)

    except Exception as e:
        print("Error in get_price_sim_matrix:", e)
        return pd.DataFrame()
    


def get_price_sim_vector(df, target_barcode, db_config):
    import mysql.connector

    conn = mysql.connector.connect(**db_config)
    cursor = conn.cursor(dictionary=True)


    cursor.execute("SELECT product_id FROM products WHERE barcode = %s", (target_barcode,))
    target_product = cursor.fetchone()
    if not target_product:
        return {}

    target_product_id = target_product['product_id']

    cursor.execute("""
        SELECT store_id, value
        FROM prices
        WHERE product_id = %s
    """, (target_product_id,))
    target_prices = {row['store_id']: row['value'] for row in cursor.fetchall()}


    other_products = df['product_id'].unique()
    other_products = [pid for pid in other_products if pid != target_product_id]

    sim_scores = {}

    for pid in map(int, other_products):
        cursor.execute("""
            SELECT store_id, value
            FROM prices
            WHERE product_id = %s
        """, (pid,))
        other_prices = {row['store_id']: row['value'] for row in cursor.fetchall()}

        common_stores = set(target_prices) & set(other_prices)
        if not common_stores:
            sim_scores[pid] = 0.0
            continue

        diffs = [
            1 - abs(target_prices[s] - other_prices[s]) / max(target_prices[s], other_prices[s])
            for s in common_stores
        ]
        sim_scores[pid] = float(sum(diffs) / len(diffs))

    conn.close()
    return sim_scores
