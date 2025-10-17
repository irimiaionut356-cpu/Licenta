from flask import Flask, jsonify
from flask import request
import mysql.connector
import traceback
from sklearn.metrics import pairwise_distances
from sklearn.metrics.pairwise import cosine_similarity
from sklearn.feature_extraction.text import CountVectorizer
import pandas as pd
from recommend_name import get_name_sim,get_top,get_name_sim_vector
from recommend_ingredients import get_ingredient_sim,get_jaccard_sim,get_jaccard_sim_vector
from recommend_overall import get_overall_sim,combine_similarity_vectors
from recommend_price import get_price_sim, get_price_sim_matrix,get_price_sim_vector
import threading
import time
import random
import smtplib
from email.mime.text import MIMEText

app = Flask(__name__)

db_config = {
    'host': 'localhost',
    'user': 'root',
    'password': 'licenta_MySQL_PASS',
    'database': 'licenta_1'
}

@app.route('/product/<barcode>', methods=['GET'])
def get_product(barcode):
    try:
        account_id = request.args.get('account_id')
        conn = mysql.connector.connect(**db_config)
        cursor = conn.cursor(dictionary=True)
        cursor.execute("SELECT product_id, name, product_img, category FROM products WHERE barcode = %s", (barcode,))
        product = cursor.fetchone()
        if not product:
            return jsonify({"error": "Product not found"}), 404
        
        product_id=product['product_id']

        if account_id:
            cursor.execute("SELECT COUNT(*) AS count FROM last_scanned_product WHERE account_id = %s ", (account_id,))
            current_count=cursor.fetchone()['count']
            if current_count>=5:
                cursor.execute("DELETE FROM last_scanned_product WHERE account_id = %s ORDER BY scan_time ASC LIMIT 1", (account_id,))
            cursor.execute("INSERT INTO last_scanned_product(account_id, product_id) VALUES(%s,%s) ON DUPLICATE KEY UPDATE scan_time = CURRENT_TIMESTAMP",(account_id,product_id))
            conn.commit()

        cursor.execute("SELECT I.INGREDIENT_NAME, IC.CONTENT FROM INGREDIENT_CONTENT IC JOIN INGREDIENTS I ON IC.INGREDIENT_ID=I.INGREDIENT_ID WHERE IC.PRODUCT_ID=%s", (product_id,))
        ingredients=cursor.fetchall()
        conn.close()
        ingredients_text="\n".join(f"{i['INGREDIENT_NAME']}:{i['CONTENT']}%" if i['CONTENT'] else i['INGREDIENT_NAME'] for i in ingredients)
        
        return jsonify({
            "product_id": product['product_id'],
            "product_name":product['name'],
            "ingredients_text":ingredients_text,
            "image_url": request.host_url.rstrip('/') + product['product_img'],
            "category":product['category']
        })
    except Exception as e:
        traceback.print_exc()
        return jsonify({"error":str(e)}),500
    
@app.route('/prices/<barcode>', methods=['GET'])
def get_prices(barcode):
    try:
        conn = mysql.connector.connect(**db_config)
        cursor = conn.cursor(dictionary=True)

        cursor.execute("SELECT product_id FROM products WHERE barcode=%s", (barcode,))
        product = cursor.fetchone()
        if not product:
            return jsonify({"error": "Product not found"}), 404
        product_id = product['product_id']

        cursor.execute("""
            SELECT s.store_id, s.store_name, s.store_img, p.value, p.last_update 
            FROM prices p 
            JOIN stores s ON p.store_id = s.store_id 
            WHERE p.product_id = %s 
            ORDER BY p.value ASC
        """, (product_id,))
        prices = cursor.fetchall()
        conn.close()
        return jsonify(prices)
    except Exception as e:
        traceback.print_exc()
        return jsonify({"error": str(e)}), 500

@app.route('/recommend/<barcode>', methods=['GET'])
def recommend_products(barcode):
    try:
        mode = request.args.get("mode", "overall")

        conn = mysql.connector.connect(**db_config)
        cursor = conn.cursor(dictionary=True)

        cursor.execute("SELECT product_id, name, category FROM products WHERE barcode = %s", (barcode,))
        product = cursor.fetchone()
        if not product:
            return jsonify({"error": "Product not found"}), 404
        product['barcode'] = barcode
        target_product_id = product['product_id']
        target_name = product['name']
        target_category = product['category']

        cursor.execute("""
            SELECT ic.product_id, ic.ingredient_id, ic.content,
                   p.name, p.barcode, p.product_img
            FROM ingredient_content ic
            JOIN products p ON ic.product_id = p.product_id
            WHERE p.category = %s
        """, (target_category,))
        rows = cursor.fetchall()
        conn.close()

        if not rows:
            return jsonify([])

        df = pd.DataFrame(rows)
        df['content'] = df['content'].fillna(0)

        if mode == "name":
            all_products_df = df.drop_duplicates("product_id")[["product_id", "name", "barcode", "product_img"]]
            all_products = all_products_df.to_dict(orient="records")
            filtered_products = [p for p in all_products if p['product_id'] != target_product_id]

            top_matches = get_top(target_name, filtered_products, top_n=3)

            for match in top_matches:
                img = match[0].get('product_img')
                if img and img.startswith('/'):
                    match[0]['product_img'] = request.host_url.rstrip('/') + img

            return jsonify([
                {
                    **match[0],
                    "similarity": round(match[1], 2)
                }
                for match in top_matches
            ])

        elif mode == "ingredients":
            ingredient_sim_vec = get_jaccard_sim_vector(df, target_product_id)
            top_3 = sorted(ingredient_sim_vec.items(), key=lambda x: x[1], reverse=True)[:3]

            all_products_df = df.drop_duplicates("product_id")[["product_id", "name", "barcode", "product_img"]]
            similar_products = all_products_df.set_index("product_id")


            for pid in similar_products.index:
                img = similar_products.at[pid, 'product_img']
                if img and img.startswith('/'):
                    similar_products.at[pid, 'product_img'] = request.host_url.rstrip('/') + img

            return jsonify([
                {
                    **similar_products.loc[pid].to_dict(),
                    "similarity": round(score, 2)
                }
                for pid, score in top_3
            ])

        elif mode == "price":
            results = get_price_sim(barcode, db_config)
            return jsonify(results)

        elif mode == "overall":

            ingredient_sim_vec = get_jaccard_sim_vector(df, target_product_id)


            all_products_df = df.drop_duplicates("product_id")[["product_id", "name", "barcode", "product_img"]]
            filtered_products_df = all_products_df[all_products_df["product_id"] != target_product_id]

            name_sim_vec = get_name_sim_vector(target_name, filtered_products_df)


            price_sim_vec = get_price_sim_vector(df, product['barcode'], db_config)

            final_scores = combine_similarity_vectors(ingredient_sim_vec, name_sim_vec, price_sim_vec)

            top_3 = sorted(final_scores.items(), key=lambda x: x[1], reverse=True)[:3]

            similar_products = filtered_products_df.set_index("product_id")

            for pid in similar_products.index:
                img = similar_products.at[pid, 'product_img']
                if img and img.startswith('/'):
                    similar_products.at[pid, 'product_img'] = request.host_url.rstrip('/') + img

            return jsonify([
                {
                    **similar_products.loc[pid].to_dict(),
                    "similarity": round(score, 2)
                }
                for pid, score in top_3
            ])

        else:
            return jsonify({"error": "Invalid recommendation mode"}), 400

    except Exception as e:
        traceback.print_exc()
        return jsonify({"error": str(e)}), 500


@app.route('/manual_search', methods=['GET'])
def search_products():
    try:
        query = request.args.get("query", "")
        if not query:
            return jsonify([])


        conn = mysql.connector.connect(**db_config)
        cursor = conn.cursor(dictionary=True)
        cursor.execute("SELECT product_id, name, barcode, product_img FROM products")
        products = cursor.fetchall()
        conn.close()


        df = pd.DataFrame(products)

        all_products = df[["product_id", "name", "barcode", "product_img"]].to_dict(orient="records")
        top_matches = get_top(query, all_products, top_n=5)
        for match in top_matches:
            img = match[0].get('product_img')
            if img and img.startswith('/'):
                match[0]['product_img'] = request.host_url.rstrip('/') + img

        return jsonify([
            {
                **match[0],
                "similarity": round(match[1], 2)
            }
            for match in top_matches
        ])
    except Exception as e:
        traceback.print_exc()
        return jsonify({"error": str(e)}), 500



@app.route('/login',methods=['POST'])
def login():
    try:
        data=request.json
        email=data.get('email')
        password=data.get('password')
        conn=mysql.connector.connect(**db_config)
        cursor=conn.cursor(dictionary=True)
        cursor.execute("SELECT * FROM accounts WHERE email=%s AND password=%s", (email,password))
        user=cursor.fetchone()
        conn.close()
        if user:
            return jsonify({"message":"Login successful","account_id":user['ACCOUNT_ID'],"name":user['NAME'],"surname":user['SURNAME'],"email":user['EMAIL']})
        else:
            return jsonify({"error":"Invalid credentials"}),401
    except Exception as e:
        traceback.print_exc()
        return jsonify({"error":str(e)}),500
        
@app.route('/history/<int:account_id>', methods=['GET'])
def scan_history(account_id):
    try:
        conn = mysql.connector.connect(**db_config)
        cursor = conn.cursor(dictionary=True)
        cursor.execute("""
            SELECT p.name, p.product_img, p.barcode, sh.scan_time
            FROM last_scanned_product sh
            JOIN products p ON sh.product_id = p.product_id
            WHERE sh.account_id = %s
            ORDER BY sh.scan_time DESC
            LIMIT 5
        """, (account_id,))
        rows = cursor.fetchall()
        for row in rows:
            img = row.get('product_img')
            if img and img.startswith('/'):
                row['product_img'] = request.host_url.rstrip('/') + img
        conn.close()
        return jsonify(rows)

    except Exception as e:
        traceback.print_exc()
        return jsonify({"error": str(e)}), 500
@app.route('/create_account',methods=['POST'])
def create_account():
    try:
        data=request.json
        name=data.get('name')
        surname=data.get('surname')
        email=data.get('email')
        password=data.get('password')

        if not all([name,surname,email,password]):
            return jsonify({"error":"Missing fields"}),400
        
        conn=mysql.connector.connect(**db_config)
        cursor=conn.cursor(dictionary=True)
        cursor.execute("SELECT * FROM accounts WHERE email=%s", (email,))
        existing=cursor.fetchone()
        if existing:
            conn.close()
            return jsonify({"error":"Account already exists"}),409
        cursor.execute("INSERT INTO ACCOUNTS (NAME,SURNAME,EMAIL,PASSWORD) VALUES (%s,%s,%s,%s)",(name,surname,email,password))
        conn.commit()
        conn.close()
        return jsonify({"message":"Account created successfully"}),201
    except Exception as e:
        traceback.print_exc()
        return jsonify({"error":str(e)}),500

@app.route('/favorites/add', methods=['POST'])
def add_to_favorites():
    try:
        data = request.json
        product_id = data.get('product_id')
        account_id = data.get('account_id')

        if not product_id or not account_id:
            return jsonify({'error': 'Missing product_id or account_id'}), 400

        conn = mysql.connector.connect(**db_config)
        cursor = conn.cursor()

        cursor.execute("""
            SELECT COUNT(*) FROM FAVORITES WHERE account_id = %s
        """, (account_id,))
        count = cursor.fetchone()[0]

        if count >= 20:
            conn.close()
            return jsonify({'error': 'Favorites limit reached (20)' }), 403


        cursor.execute("""
            INSERT INTO FAVORITES (PRODUCT_ID, ACCOUNT_ID)
            SELECT %s, %s FROM DUAL
            WHERE NOT EXISTS (
                SELECT 1 FROM FAVORITES WHERE PRODUCT_ID = %s AND ACCOUNT_ID = %s
            )
        """, (product_id, account_id, product_id, account_id))

        conn.commit()
        conn.close()

        return jsonify({'message': 'Product added to favorites'}), 200

    except Exception as e:
        traceback.print_exc()
        return jsonify({'error': str(e)}), 500

@app.route('/favorites/<int:account_id>', methods=['GET'])
def get_favorites(account_id):
    try:
        conn = mysql.connector.connect(**db_config)
        cursor = conn.cursor(dictionary=True)

        cursor.execute("""
            SELECT p.name, p.product_img, p.barcode
            FROM FAVORITES f
            JOIN PRODUCTS p ON f.product_id = p.product_id
            WHERE f.account_id = %s
        """, (account_id,))
        
        favorites = cursor.fetchall()
        for fav in favorites:
            img = fav.get('product_img')
            if img and img.startswith('/'):
                fav['product_img'] = request.host_url.rstrip('/') + img
        conn.close()
        return jsonify(favorites)


    except Exception as e:
        traceback.print_exc()
        return jsonify({'error': str(e)}), 500

@app.route('/favorites/remove', methods=['DELETE'])
def remove_from_favorites():
    try:
        product_id = request.args.get("product_id")
        account_id = request.args.get("account_id")
        barcode = request.args.get("barcode")

        if not account_id:
            return jsonify({'error': 'Missing account_id'}), 400

        conn = mysql.connector.connect(**db_config)
        cursor = conn.cursor()

        if not product_id and barcode:
            cursor.execute("SELECT product_id FROM PRODUCTS WHERE barcode = %s", (barcode,))
            row = cursor.fetchone()
            if row:
                product_id = row[0]
            else:
                conn.close()
                return jsonify({'error': 'Product not found'}), 404

        if not product_id:
            conn.close()
            return jsonify({'error': 'Missing product_id or valid barcode'}), 400

        cursor.execute("DELETE FROM FAVORITES WHERE product_id = %s AND account_id = %s", (product_id, account_id))
        conn.commit()
        conn.close()

        return jsonify({'message': 'Removed from favorites'}), 200

    except Exception as e:
        traceback.print_exc()
        return jsonify({'error': str(e)}), 500

@app.route('/compare', methods=['POST'])
def compare_products():
    try:
        data = request.get_json()
        barcodes = data.get('barcodes', [])

        if not barcodes or len(barcodes) != 2:
            return jsonify({'error': 'Exactly two barcodes are required for comparison'}), 400

        conn = mysql.connector.connect(**db_config)
        cursor = conn.cursor(dictionary=True)

        results = []
        all_ingredients = set()
        all_stores = set()
        ingredient_maps = []
        price_maps = []


        categories = set()
        products_info = []
        for barcode in barcodes:
            cursor.execute("SELECT product_id, name, product_img, category FROM products WHERE barcode = %s", (barcode,))
            product = cursor.fetchone()
            if not product:
                conn.close()
                return jsonify({'error': f'Product with barcode {barcode} not found'}), 404
            categories.add(product['category'])
            products_info.append(product)

        if len(categories) > 1:
            conn.close()
            return jsonify({'error': 'Products are from different categories and cannot be compared.'}), 400


        for idx, product in enumerate(products_info):
            barcode = barcodes[idx]
            product_id = product['product_id']

            cursor.execute("""
                SELECT I.INGREDIENT_NAME, IC.CONTENT
                FROM INGREDIENT_CONTENT IC
                JOIN INGREDIENTS I ON IC.INGREDIENT_ID = I.INGREDIENT_ID
                WHERE IC.PRODUCT_ID = %s
            """, (product_id,))
            ingredients = cursor.fetchall()
            ingredient_map = {
                i['INGREDIENT_NAME']: f"{i['CONTENT']}%" if i['CONTENT'] is not None else "-"
                for i in ingredients
            }
            all_ingredients.update(ingredient_map.keys())
            ingredient_maps.append(ingredient_map)


            cursor.execute("""
                SELECT S.store_name, P.value
                FROM PRICES P
                JOIN STORES S ON P.store_id = S.store_id
                WHERE P.product_id = %s
            """, (product_id,))
            prices = cursor.fetchall()
            price_map = {
                p['store_name']: round(p['value'], 2)
                for p in prices
            }
            all_stores.update(price_map.keys())
            price_maps.append(price_map)


            results.append({
                "barcode": barcode,
                "product_name": product['name'],
                "image_url": request.host_url.rstrip('/') + product['product_img'],
            })


        ingredients_table = []
        for ing in sorted(all_ingredients):
            row = {
                "ingredient": ing,
                "product_1": ingredient_maps[0].get(ing, "-"),
                "product_2": ingredient_maps[1].get(ing, "-")
            }
            ingredients_table.append(row)

        prices_table = []
        for store in sorted(all_stores):
            row = {
                "store": store,
                "product_1": f"{price_maps[0].get(store, '-')}" if store in price_maps[0] else "-",
                "product_2": f"{price_maps[1].get(store, '-')}" if store in price_maps[1] else "-"
            }
            prices_table.append(row)

        conn.close()

        return jsonify({
            "products": results,
            "ingredients_comparison": ingredients_table,
            "prices_comparison": prices_table
        })

    except Exception as e:
        traceback.print_exc()
        return jsonify({'error': str(e)}), 500

@app.route('/report_price', methods=['POST'])
def report_price():
    try:
        data = request.json
        product_id = data.get('product_id')
        store_id = data.get('store_id')
        account_id = data.get('account_id')
        reported_price = data.get('reported_price')

        if not all([product_id, store_id, account_id, reported_price]):
            return jsonify({'error': 'Missing fields'}), 400


        try:
            price = float(reported_price)
            if price <= 0:
                return jsonify({'error': 'Price must be greater than zero'}), 400
        except ValueError:
            return jsonify({'error': 'Invalid price format'}), 400

        conn = mysql.connector.connect(**db_config)
        cursor = conn.cursor(dictionary=True)


        cursor.execute("""
            SELECT report_time FROM price_reports
            WHERE account_id = %s AND product_id = %s AND store_id = %s
            ORDER BY report_time DESC LIMIT 1
        """, (account_id, product_id, store_id))
        last_report = cursor.fetchone()

        if last_report:
            cursor.execute("SELECT TIMESTAMPDIFF(MINUTE, %s, NOW()) AS minutes_diff", (last_report['report_time'],))
            minutes_diff = cursor.fetchone()['minutes_diff']
            if minutes_diff < 5:
                return jsonify({'error': f'You\'ve already submitted a price for this store. Please wait {5 - minutes_diff} more minute(s) before trying again.'}), 429

        cursor.execute("""
            INSERT INTO price_reports (product_id, store_id, account_id, reported_price)
            VALUES (%s, %s, %s, %s)
        """, (product_id, store_id, account_id, price))


        cursor.execute("""
            SELECT COUNT(*) AS count FROM prices WHERE product_id = %s AND store_id = %s
        """, (product_id, store_id))
        exists = cursor.fetchone()['count']
        if exists == 0:
            cursor.execute("""
                INSERT INTO prices (product_id, store_id, value, last_update)
                VALUES (%s, %s, %s, NOW())
            """, (product_id, store_id, price))


        conn.commit()
        conn.close()

        return jsonify({'message': 'Price report submitted successfully!'}), 200

    except Exception as e:
        traceback.print_exc()
        return jsonify({'error': str(e)}), 500


@app.route('/recompute_prices', methods=['POST'])
def recompute_prices():
    try:
        conn = mysql.connector.connect(**db_config)
        cursor = conn.cursor(dictionary=True)


        cursor.execute("""
            SELECT 
                product_id,
                store_id,
                ROUND(AVG(reported_price), 2) AS avg_price,
                COUNT(DISTINCT account_id) AS unique_accounts
            FROM 
                price_reports
            WHERE 
                report_time >= NOW() - INTERVAL 1 HOUR
            GROUP BY 
                product_id, store_id
            HAVING 
                unique_accounts >= 3;
        """)
        rows = cursor.fetchall()


        for row in rows:
            cursor.execute("""
                UPDATE prices
                SET value = %s, last_update = NOW()
                WHERE product_id = %s AND store_id = %s
            """, (row['avg_price'], row['product_id'], row['store_id']))

        conn.commit()
        conn.close()

        return jsonify({'message': f'Updated {len(rows)} prices based on user consensus'}), 200

    except Exception as e:
        traceback.print_exc()
        return jsonify({'error': str(e)}), 500

@app.route('/all_stores/<barcode>', methods=['GET'])
def get_all_stores_with_optional_prices(barcode):
    try:
        conn = mysql.connector.connect(**db_config)
        cursor = conn.cursor(dictionary=True)

        cursor.execute("SELECT product_id FROM products WHERE barcode=%s", (barcode,))
        product = cursor.fetchone()
        if not product:
            return jsonify({"error": "Product not found"}), 404
        product_id = product['product_id']

        cursor.execute("SELECT store_id, store_name, store_img FROM stores")
        all_stores = cursor.fetchall()

        cursor.execute("SELECT store_id, value, last_update FROM prices WHERE product_id = %s", (product_id,))
        existing_prices = cursor.fetchall()
        price_map = {p['store_id']: p for p in existing_prices}

        result = []
        for store in all_stores:
            store_id = store['store_id']
            entry = {
                "store_id": store_id,
                "store_name": store['store_name'],
                "store_img": store['store_img'],
                "value": price_map.get(store_id, {}).get('value'),
                "last_update": price_map.get(store_id, {}).get('last_update')
            }
            result.append(entry)

        conn.close()
        return jsonify(result)
    except Exception as e:
        traceback.print_exc()
        return jsonify({"error": str(e)}), 500

recovery_codes = {}
@app.route('/start_password_recovery', methods=['POST'])
def start_password_recovery():
    try:
        data = request.json
        email = data.get('email')

        if not email:
            return jsonify({'error': 'Email is required'}), 400

        conn = mysql.connector.connect(**db_config)
        cursor = conn.cursor(dictionary=True)


        cursor.execute("SELECT * FROM accounts WHERE email = %s", (email,))
        account = cursor.fetchone()
        if not account:
            conn.close()
            return jsonify({'error': 'No account with this email'}), 404

        code = f"{random.randint(100000, 999999)}"

        cursor.execute("""
            INSERT INTO password_reset_codes (email, code)
            VALUES (%s, %s)
            ON DUPLICATE KEY UPDATE code = VALUES(code), created_at = CURRENT_TIMESTAMP
        """, (email, code))

        conn.commit()
        conn.close()

        send_recovery_email(email, code)

        return jsonify({'message': 'Recovery code sent'}), 200

    except Exception as e:
        traceback.print_exc()
        return jsonify({'error': str(e)}), 500

@app.route('/verify_code', methods=['POST'])
def verify_code():
    try:
        data = request.json
        email = data.get('email')
        code = data.get('code')

        if not email or not code:
            return jsonify({'error': 'Missing email or code'}), 400

        conn = mysql.connector.connect(**db_config)
        cursor = conn.cursor(dictionary=True)

        cursor.execute("""
            SELECT code, created_at
            FROM password_reset_codes
            WHERE email = %s
        """, (email,))
        row = cursor.fetchone()
        conn.close()

        if not row:
            return jsonify({'error': 'No recovery request found for this email'}), 404


        from datetime import datetime, timedelta
        if datetime.utcnow() - row['created_at'] > timedelta(minutes=10):
            return jsonify({'error': 'Code expired'}), 410

        if row['code'] != code:
            return jsonify({'error': 'Invalid code'}), 401

        return jsonify({'message': 'Code verified'}), 200

    except Exception as e:
        traceback.print_exc()
        return jsonify({'error': str(e)}), 500

@app.route('/reset_password', methods=['POST'])
def reset_password():
    try:
        data = request.json
        email = data.get('email')
        code = data.get('code')
        new_password = data.get('new_password')

        if not all([email, code, new_password]):
            return jsonify({'error': 'Missing fields'}), 400

        conn = mysql.connector.connect(**db_config)
        cursor = conn.cursor(dictionary=True)


        cursor.execute("SELECT code FROM password_reset_codes WHERE email = %s", (email,))
        row = cursor.fetchone()

        if not row or row['code'] != code:
            conn.close()
            return jsonify({'error': 'Invalid recovery code'}), 401


        cursor.execute("UPDATE accounts SET password = %s WHERE email = %s", (new_password, email))


        cursor.execute("DELETE FROM password_reset_codes WHERE email = %s", (email,))

        conn.commit()
        conn.close()

        return jsonify({'message': 'Password successfully updated'}), 200

    except Exception as e:
        traceback.print_exc()
        return jsonify({'error': str(e)}), 500
 
@app.route('/change_password', methods=['POST'])
def change_password():
    try:
        data = request.json
        email = data.get('email')
        current_password = data.get('current_password')
        new_password = data.get('new_password')

        if not all([email, current_password, new_password]):
            return jsonify({'error': 'Missing fields'}), 400

        conn = mysql.connector.connect(**db_config)
        cursor = conn.cursor(dictionary=True)

        cursor.execute("SELECT * FROM accounts WHERE email = %s AND password = %s", (email, current_password))
        user = cursor.fetchone()

        if not user:
            conn.close()
            return jsonify({'error': 'Current password is incorrect'}), 401


        cursor.execute("UPDATE accounts SET password = %s WHERE email = %s", (new_password, email))
        conn.commit()
        conn.close()

        return jsonify({'message': 'Password changed successfully'}), 200

    except Exception as e:
        traceback.print_exc()
        return jsonify({'error': str(e)}), 500

@app.route('/delete_account/<int:account_id>', methods=['DELETE'])
def delete_account(account_id):
    try:
        conn = mysql.connector.connect(**db_config)
        cursor = conn.cursor()


        cursor.execute("DELETE FROM favorites WHERE account_id = %s", (account_id,))


        cursor.execute("DELETE FROM price_reports WHERE account_id = %s", (account_id,))

        cursor.execute("DELETE FROM last_scanned_product WHERE account_id = %s", (account_id,))


        cursor.execute("DELETE FROM password_reset_codes WHERE email IN (SELECT email FROM accounts WHERE account_id = %s)", (account_id,))

        cursor.execute("DELETE FROM accounts WHERE account_id = %s", (account_id,))

        conn.commit()
        conn.close()

        return jsonify({'message': 'Account deleted successfully'}), 200
    except Exception as e:
        traceback.print_exc()
        return jsonify({'error': str(e)}), 500

@app.route('/update_name', methods=['POST'])
def update_name():
    try:
        data = request.json
        account_id = data.get('account_id')
        new_name = data.get('name')
        new_surname = data.get('surname')

        if not all([account_id, new_name, new_surname]):
            return jsonify({'error': 'Missing fields'}), 400

        conn = mysql.connector.connect(**db_config)
        cursor = conn.cursor()

        cursor.execute("""
            UPDATE accounts 
            SET name = %s, surname = %s 
            WHERE account_id = %s
        """, (new_name, new_surname, account_id))

        conn.commit()
        conn.close()

        return jsonify({'message': 'Name and surname updated successfully'}), 200

    except Exception as e:
        traceback.print_exc()
        return jsonify({'error': str(e)}), 500



def auto_recompute():
    while True:
        try:
            print("[AUTO] Recomputing prices...")
            with app.app_context():
                recompute_prices()
        except Exception as e:
            print("[AUTO] Error: ", str(e))
        time.sleep(600)
threading.Thread(target=auto_recompute,daemon=True).start()

def generate_code(length=6):
    return ''.join(random.choices('0123456789', k=length))

def send_recovery_email(to_email, code):
    sender_email = "ionutirimia10a@gmail.com"
    app_password = "sygk bzme ynbn dxhb"

    msg = MIMEText(f"Your recovery code is: {code}")
    msg['Subject'] = 'Password Recovery'
    msg['From'] = sender_email
    msg['To'] = to_email

    try:
        server = smtplib.SMTP("smtp.gmail.com", 587)
        server.starttls()
        server.login(sender_email, app_password)
        server.send_message(msg)
        server.quit()
        print("Recovery email sent successfully!")
    except Exception as e:
        print("Failed to send recovery email:", e)


if __name__ == '__main__':
    app.run(host='0.0.0.0', port=5000, debug=True)
