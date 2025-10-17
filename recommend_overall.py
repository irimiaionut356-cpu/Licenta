def get_overall_sim(ingredient_sim_df,name_sim_df,price_sim_df):
    return 0.5*ingredient_sim_df+0.3*name_sim_df+0.2*price_sim_df

def combine_similarity_vectors(ingredient_sim, name_sim, price_sim,
                                w1=0.6, w2=0.3, w3=0.1):
    all_keys = set(ingredient_sim) | set(name_sim) | set(price_sim)
    final_scores = {}

    for pid in all_keys:
        ing = ingredient_sim.get(pid, 0.0)
        name = name_sim.get(pid, 0.0)
        price = price_sim.get(pid, 0.0)
        final_scores[pid] = w1 * ing + w2 * name + w3 * price
    return final_scores
